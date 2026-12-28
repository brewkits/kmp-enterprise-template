package com.kmp.base.core.database

import com.kmp.base.core.logger.catching
import com.kmp.base.core.logger.AppLogger
import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import com.kmp.base.core.common.security.DatabaseSecurityKeyProvider
import com.kmp.base.core.common.security.DatabaseKeyCorruptedException

/**
 * Android implementation of DatabaseSecurityKeyProvider.
 * Generates an AES master key in KeyStore (StrongBox/Keymaster protected)
 * and uses it to encrypt/decrypt the database passcode stored in private SharedPreferences.
 */
public open class AndroidDatabaseSecurityKeyProvider(
    private val context: Context
) : DatabaseSecurityKeyProvider {
    internal companion object {
        /**
         * True only when the wrapped database key can never be unwrapped again:
         * - [AEADBadTagException]: the GCM tag does not verify, i.e. the ciphertext was produced by
         *   a different master key (the Keystore entry was regenerated or wiped);
         * - [KeyPermanentlyInvalidatedException]: the OS invalidated the key (e.g. lock-screen reset);
         * - [UnrecoverableKeyException]: the Keystore entry is unusable;
         * - [IllegalArgumentException]: the stored Base64 is malformed.
         */
        internal fun isPermanentKeyLoss(e: Throwable): Boolean =
            e is AEADBadTagException ||
                e is KeyPermanentlyInvalidatedException ||
                e is UnrecoverableKeyException ||
                e is IllegalArgumentException

        private const val KEY_ALIAS = "db_master_key_alias"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val PREFS_NAME = "db_security_prefs"
        private const val ENCRYPTED_KEY_PREF = "encrypted_db_key"
        private const val IV_PREF = "db_key_iv"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val MASTER_KEY_BITS = 256
        private const val GCM_TAG_BITS = 128
        private const val KEY_SIZE_BYTES = 32 // 256-bit
    }

    // Memoised so that concurrent callers cannot each run the read-or-generate sequence.
    // CommonAesCrypto calls getDatabaseKey() on *every* encrypt/decrypt, and MyApplication
    // warms the database up in parallel on Dispatchers.IO, so without this two callers could
    // both find SharedPreferences empty and generate two different keys — the last write
    // winning while the other had already encrypted data with the loser. The next launch
    // would then fail to decrypt and hit DatabaseManager's deleteDatabase() recovery path,
    // silently wiping all local data.
    @Volatile
    private var cachedKey: ByteArray? = null
    private val keyLock = Any()

    override fun getOrCreateKey(): ByteArray =
        cachedKey ?: synchronized(keyLock) {
            cachedKey ?: loadOrGenerateKey().also { cachedKey = it }
        }

    /**
     * `internal open` purely as a test seam: Robolectric does not provide the "AndroidKeyStore"
     * JCA provider, so the Keystore path cannot run under unit test. Tests override this to
     * supply key material and assert the caching/locking behaviour above, which is where the
     * data-loss bug lived.
     */
    internal open fun loadOrGenerateKey(): ByteArray {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

        // 1. Ensure master key exists in Android Keystore
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )

            fun specBuilder() =
                KeyGenParameterSpec
                    .Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    ).setKeySize(MASTER_KEY_BITS)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)

            // StrongBox security backing if available (API 28+). setIsStrongBoxBacked(true) itself
            // never throws — the hardware check happens inside generateKey(), which throws
            // StrongBoxUnavailableException on devices that declare the API but lack the chip.
            // That failure must be caught here too, with a fallback retry, not just the builder call.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                catching {
                    keyGenerator.init(specBuilder().setIsStrongBoxBacked(true).build())
                    keyGenerator.generateKey()
                }.onFailure {
                    AppLogger.w("DatabaseKey", "No StrongBox on this device; using the TEE", it)
                    keyGenerator.init(specBuilder().build())
                    keyGenerator.generateKey()
                }
            } else {
                keyGenerator.init(specBuilder().build())
                keyGenerator.generateKey()
            }
        }

        val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val encryptedKeyBase64 = sharedPrefs.getString(ENCRYPTED_KEY_PREF, null)
        val ivBase64 = sharedPrefs.getString(IV_PREF, null)

        if (encryptedKeyBase64 != null && ivBase64 != null) {
            // 2. Decrypt the database passcode using the master key from Keystore
            val unwrapped = catching {
                val encryptedBytes = Base64.decode(encryptedKeyBase64, Base64.DEFAULT)
                val iv = Base64.decode(ivBase64, Base64.DEFAULT)

                val secretKey = keyStore.getKey(KEY_ALIAS, null) as SecretKey
                val cipher = Cipher.getInstance(TRANSFORMATION)
                val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)

                cipher.doFinal(encryptedBytes)
            }.getOrElse { e ->
                // Only a provably permanent loss may fall through to generating a new key: that
                // makes the existing encrypted database unreadable, and the recovery path then
                // deletes it. Anything else (a busy or restarting Keystore daemon, a provider
                // error) is surfaced instead, so the next launch can still open the user's data.
                if (!isPermanentKeyLoss(e)) {
                    throw DatabaseKeyCorruptedException(
                        "Could not unwrap the database key (${e::class.simpleName}); keeping the existing key.",
                        e
                    )
                }
                sharedPrefs.edit().clear().commit()
                null
            }
            if (unwrapped != null) return unwrapped
        }

        // 3. Generate a new database passcode and encrypt it using the master key
        val rawKey = ByteArray(KEY_SIZE_BYTES)
        SecureRandom().nextBytes(rawKey)

        val secretKey = keyStore.getKey(KEY_ALIAS, null) as SecretKey
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)

        val encryptedBytes = cipher.doFinal(rawKey)
        val iv = cipher.iv

        // commit(), not apply(): apply() writes asynchronously, so a process death between
        // returning this key and the write landing would leave the database encrypted with a
        // key that was never persisted — unrecoverable on next launch. The synchronous write
        // costs a few milliseconds and happens once per install.
        val persisted = sharedPrefs
            .edit()
            .putString(ENCRYPTED_KEY_PREF, Base64.encodeToString(encryptedBytes, Base64.DEFAULT))
            .putString(IV_PREF, Base64.encodeToString(iv, Base64.DEFAULT))
            .commit()

        if (!persisted) {
            throw DatabaseKeyCorruptedException(
                "Failed to persist the wrapped database key to SharedPreferences. " +
                    "Continuing would encrypt the database with a key that cannot be recovered."
            )
        }

        return rawKey
    }
}
