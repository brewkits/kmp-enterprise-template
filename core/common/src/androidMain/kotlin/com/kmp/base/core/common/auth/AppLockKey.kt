package com.kmp.base.core.common.auth

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The hardware-bound app-lock secret behind [AndroidBiometricAuthManager.unlockWithDeviceKey].
 *
 * An AES-256-GCM Android Keystore key that:
 * - can be used only right after a class-3 (strong) biometric authentication, once per use;
 * - is permanently invalidated by Keystore when a biometric is enrolled or removed.
 *
 * First unlock (enrolment): the authorised cipher encrypts 32 random bytes; the ciphertext,
 * its IV and the SHA-256 of the plaintext are kept in private SharedPreferences (none of them
 * is secret on its own). Every later unlock: the authorised cipher must decrypt that ciphertext
 * back to the same digest. A forged "success" callback has no authorised cipher and fails.
 */
internal class AppLockKey(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val keyStore: KeyStore by lazy { KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) } }

    /** Thrown by [cipherForUnlock] when the key was invalidated by a biometric change. */
    class Invalidated(
        cause: Throwable
    ) : Exception("App-lock key invalidated by a biometric change", cause)

    /**
     * The cipher to hand to BiometricPrompt: encryption on the first unlock, decryption after.
     * @throws Invalidated if biometrics changed since enrolment.
     */
    fun cipherForUnlock(): Cipher {
        val sealed = prefs.getString(KEY_SEALED, null)
        val iv = prefs.getString(KEY_IV, null)
        if (sealed != null && iv != null && !keyStore.containsAlias(ALIAS)) {
            // Enrolment without its key (Keystore cleared): the old secret is unrecoverable.
            throw Invalidated(IllegalStateException("App-lock key missing"))
        }
        val key = (keyStore.getKey(ALIAS, null) as? SecretKey) ?: generateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        try {
            if (sealed != null && iv != null) {
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv.decodeBase64()))
            } else {
                cipher.init(Cipher.ENCRYPT_MODE, key)
            }
        } catch (e: KeyPermanentlyInvalidatedException) {
            throw Invalidated(e)
        }
        return cipher
    }

    /**
     * Completes an unlock with the cipher BiometricPrompt authorised. Returns `true` when the
     * hardware produced the enrolled secret (or, on first use, when enrolment was stored).
     */
    @Suppress("ReturnCount")
    fun complete(authorised: Cipher): Boolean {
        val sealed = prefs.getString(KEY_SEALED, null)
        return if (sealed == null) {
            val secret = ByteArray(SECRET_BYTES).also { SecureRandom().nextBytes(it) }
            val ciphertext = authorised.doFinal(secret)
            prefs
                .edit()
                .putString(KEY_SEALED, ciphertext.encodeBase64())
                .putString(KEY_IV, authorised.iv.encodeBase64())
                .putString(KEY_DIGEST, sha256(secret).encodeBase64())
                .commit()
        } else {
            val secret = runCatching { authorised.doFinal(sealed.decodeBase64()) }.getOrNull() ?: return false
            val expected = prefs.getString(KEY_DIGEST, null)?.decodeBase64() ?: return false
            MessageDigest.isEqual(sha256(secret), expected)
        }
    }

    fun reset() {
        runCatching { keyStore.deleteEntry(ALIAS) }
        prefs.edit().clear().commit()
    }

    private fun generateKey(): SecretKey {
        val builder = KeyGenParameterSpec
            .Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(AES_KEY_BITS)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // 0 = authenticate for every use; strong biometric only, no PIN fallback.
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        return KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            .apply { init(builder.build()) }
            .generateKey()
    }

    private fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

    private fun ByteArray.encodeBase64(): String =
        java.util.Base64
            .getEncoder()
            .encodeToString(this)

    private fun String.decodeBase64(): ByteArray =
        java.util.Base64
            .getDecoder()
            .decode(this)

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "kmpbase.app_lock.v1"
        const val PREFS = "app_lock_v1"
        const val KEY_SEALED = "sealed"
        const val KEY_IV = "iv"
        const val KEY_DIGEST = "digest"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val AES_KEY_BITS = 256
        const val GCM_TAG_BITS = 128
        const val SECRET_BYTES = 32
    }
}
