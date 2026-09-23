package com.kmp.base.core.database

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import com.kmp.base.core.common.security.DatabaseSecurityKeyProvider

/**
 * Android implementation of DatabaseSecurityKeyProvider.
 * Generates an AES master key in KeyStore (StrongBox/Keymaster protected)
 * and uses it to encrypt/decrypt the database passcode stored in private SharedPreferences.
 */
public class AndroidDatabaseSecurityKeyProvider(
    private val context: Context
) : DatabaseSecurityKeyProvider {
    private companion object {
        private const val KEY_ALIAS = "db_master_key_alias"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val PREFS_NAME = "db_security_prefs"
        private const val ENCRYPTED_KEY_PREF = "encrypted_db_key"
        private const val IV_PREF = "db_key_iv"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SIZE_BYTES = 32 // 256-bit
    }

    override fun getOrCreateKey(): ByteArray {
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
                    ).setKeySize(256)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)

            // StrongBox security backing if available (API 28+). setIsStrongBoxBacked(true) itself
            // never throws — the hardware check happens inside generateKey(), which throws
            // StrongBoxUnavailableException on devices that declare the API but lack the chip.
            // That failure must be caught here too, with a fallback retry, not just the builder call.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    keyGenerator.init(specBuilder().setIsStrongBoxBacked(true).build())
                    keyGenerator.generateKey()
                } catch (e: Throwable) {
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
            try {
                val encryptedBytes = Base64.decode(encryptedKeyBase64, Base64.DEFAULT)
                val iv = Base64.decode(ivBase64, Base64.DEFAULT)

                val secretKey = keyStore.getKey(KEY_ALIAS, null) as SecretKey
                val cipher = Cipher.getInstance(TRANSFORMATION)
                val spec = GCMParameterSpec(128, iv)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)

                return cipher.doFinal(encryptedBytes)
            } catch (e: Exception) {
                // Key corruption or rotation occurred
                // Clear prefs to trigger regeneration
                sharedPrefs.edit().clear().apply()
            }
        }

        // 3. Generate a new database passcode and encrypt it using the master key
        val rawKey = ByteArray(KEY_SIZE_BYTES)
        SecureRandom().nextBytes(rawKey)

        val secretKey = keyStore.getKey(KEY_ALIAS, null) as SecretKey
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)

        val encryptedBytes = cipher.doFinal(rawKey)
        val iv = cipher.iv

        sharedPrefs
            .edit()
            .putString(ENCRYPTED_KEY_PREF, Base64.encodeToString(encryptedBytes, Base64.DEFAULT))
            .putString(IV_PREF, Base64.encodeToString(iv, Base64.DEFAULT))
            .apply()

        return rawKey
    }
}
