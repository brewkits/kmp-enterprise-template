package com.kmp.base.core.storage

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import com.kmp.base.core.common.util.generateSecureRandomBytes
import com.kmp.base.core.common.security.EncryptionKeyProvider
import com.kmp.base.core.common.security.DatabaseKeyCorruptedException

/**
 * Enterprise Security: Provides the 256-bit encryption key for SQLCipher / Encrypted Database.
 * This key is generated dynamically and stored securely in Keychain/Keystore (KVault).
 */
@OptIn(ExperimentalEncodingApi::class)
class SecureEncryptionKeyProvider(
    private val secureStorage: SecureStorage
) : EncryptionKeyProvider {
    companion object {
        private const val DB_KEY_ALIAS = "database_encryption_key_v2"
        private const val KEY_SIZE_BYTES = 32 // 256-bit key
    }

    override suspend fun getDatabaseKey(): ByteArray {
        val existingKeyBase64 = secureStorage.getString(DB_KEY_ALIAS)

        if (existingKeyBase64 != null) {
            // FIX: Silent key regeneration on decode failure was catastrophic.
            // Throw a typed exception so the caller can handle it explicitly.
            val decoded = try {
                Base64.decode(existingKeyBase64)
            } catch (e: Exception) {
                throw DatabaseKeyCorruptedException(
                    "Stored encryption key is corrupted and cannot be decoded. " +
                        "The existing encrypted database is inaccessible.",
                    cause = e
                )
            }
            return decoded
        }

        // First launch: generate a 256-bit key using the platform CSPRNG.
        return generateAndPersistNewKey()
    }

    /**
     * Wipes the stored key and generates a fresh one.
     */
    suspend fun resetKey(): ByteArray {
        secureStorage.remove(DB_KEY_ALIAS)
        return generateAndPersistNewKey()
    }

    private suspend fun generateAndPersistNewKey(): ByteArray {
        val newKey = generateSecureRandomBytes(KEY_SIZE_BYTES)
        secureStorage.saveString(DB_KEY_ALIAS, Base64.encode(newKey))
        return newKey
    }
}
