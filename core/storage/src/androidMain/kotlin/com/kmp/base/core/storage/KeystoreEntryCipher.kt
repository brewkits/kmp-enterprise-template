package com.kmp.base.core.storage

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.kmp.base.core.logger.AppLogger
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * [EntryCipher] backed by two Android Keystore keys that never leave secure hardware (TEE):
 * an AES-256-GCM key for values and an HMAC-SHA256 key for entry names.
 *
 * The keys are not bound to user authentication or to an unlocked device: background work
 * (token refresh, push registration, outbox sync) must read the session while the screen is
 * locked. StrongBox is not used for the same reason it would hurt: every read would cost tens
 * of milliseconds on the secure element, at every launch.
 *
 * If either key is missing (Keystore cleared, restored backup), both are recreated and
 * [onKeysReset] is called so the storage drops entries that can no longer be read.
 */
internal class KeystoreEntryCipher(
    private val onKeysReset: () -> Unit,
) : EntryCipher {
    private val keyStore: KeyStore by lazy { KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) } }

    @Volatile
    private var keys: Keys? = null
    private val names = ConcurrentHashMap<String, String>()

    private class Keys(
        val aes: SecretKey,
        val hmac: SecretKey
    )

    private fun keys(): Keys =
        keys ?: synchronized(this) {
            keys ?: loadOrCreate().also { keys = it }
        }

    private fun loadOrCreate(): Keys {
        val aes = keyStore.getKey(AES_ALIAS, null) as? SecretKey
        val hmac = keyStore.getKey(HMAC_ALIAS, null) as? SecretKey
        if (aes != null && hmac != null) return Keys(aes, hmac)

        val partial = aes != null || hmac != null
        if (partial) {
            AppLogger.w(TAG, "Secure storage keys incomplete; recreating them and dropping stored entries")
        }
        runCatching { keyStore.deleteEntry(AES_ALIAS) }
        runCatching { keyStore.deleteEntry(HMAC_ALIAS) }
        names.clear()
        onKeysReset()
        return Keys(aes = generateAesKey(), hmac = generateHmacKey())
    }

    private fun generateAesKey(): SecretKey =
        KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            .apply {
                init(
                    KeyGenParameterSpec
                        .Builder(AES_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setKeySize(AES_KEY_BITS)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        // Keystore picks the IV, so an IV can never be reused by mistake.
                        .setRandomizedEncryptionRequired(true)
                        .build()
                )
            }.generateKey()

    private fun generateHmacKey(): SecretKey =
        KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
            .apply {
                init(KeyGenParameterSpec.Builder(HMAC_ALIAS, KeyProperties.PURPOSE_SIGN).build())
            }.generateKey()

    override fun entryName(key: String): String =
        names.getOrPut(key) {
            val mac = Mac.getInstance(HMAC_ALGORITHM).apply { init(keys().hmac) }
            mac.doFinal("$NAME_DOMAIN$key".encodeToByteArray()).toHex()
        }

    override fun seal(
        entryName: String,
        plaintext: ByteArray
    ): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keys().aes)
        cipher.updateAAD(entryName.encodeToByteArray())
        val ciphertext = cipher.doFinal(plaintext)
        return cipher.iv + ciphertext
    }

    override fun open(
        entryName: String,
        sealed: ByteArray
    ): ByteArray {
        require(sealed.size > GCM_IV_BYTES) { "Sealed entry too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keys().aes, GCMParameterSpec(GCM_TAG_BITS, sealed, 0, GCM_IV_BYTES))
        cipher.updateAAD(entryName.encodeToByteArray())
        return cipher.doFinal(sealed, GCM_IV_BYTES, sealed.size - GCM_IV_BYTES)
    }

    private companion object {
        const val TAG = "SecureStorage"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val AES_ALIAS = SECURE_STORE_AES_ALIAS
        const val HMAC_ALIAS = "kmpbase.secure_store.v3.hmac"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val HMAC_ALGORITHM = "HmacSHA256"
        const val AES_KEY_BITS = 256
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128

        /** Domain separation, so these HMACs can never collide with another use of the key. */
        const val NAME_DOMAIN = "secure-store-entry:v1:"
    }
}

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

/**
 * Where the secure store's value key lives, read from the Keystore's own [android.security.keystore.KeyInfo],
 * for the demo's Security tab. Looks the key up only: if it does not exist yet this answers
 * [KeystoreProtection.NOT_CREATED] and never creates one (creating it resets the store).
 */
public object SecureStoreKeystore {
    public fun protection(): KeystoreProtection =
        runCatching {
            val keyStore = KeyStore.getInstance(STORE).apply { load(null) }
            val key = keyStore.getKey(SECURE_STORE_AES_ALIAS, null) as? SecretKey
                ?: return KeystoreProtection.NOT_CREATED
            val info = javax.crypto.SecretKeyFactory
                .getInstance(key.algorithm, STORE)
                .getKeySpec(key, android.security.keystore.KeyInfo::class.java) as android.security.keystore.KeyInfo
            protectionOf(info)
        }.getOrDefault(KeystoreProtection.UNKNOWN)

    private fun protectionOf(info: android.security.keystore.KeyInfo): KeystoreProtection =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            when (info.securityLevel) {
                KeyProperties.SECURITY_LEVEL_STRONGBOX -> KeystoreProtection.STRONGBOX
                KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> KeystoreProtection.TRUSTED_ENVIRONMENT
                KeyProperties.SECURITY_LEVEL_SOFTWARE -> KeystoreProtection.SOFTWARE
                else -> KeystoreProtection.UNKNOWN
            }
        } else {
            @Suppress("DEPRECATION")
            if (info.isInsideSecureHardware) KeystoreProtection.TRUSTED_ENVIRONMENT else KeystoreProtection.SOFTWARE
        }

    private const val STORE = "AndroidKeyStore"
}

private const val SECURE_STORE_AES_ALIAS = "kmpbase.secure_store.v3.aes"

/** Where an Android Keystore key is kept, as the Keystore reports it. */
public enum class KeystoreProtection { STRONGBOX, TRUSTED_ENVIRONMENT, SOFTWARE, NOT_CREATED, UNKNOWN }
