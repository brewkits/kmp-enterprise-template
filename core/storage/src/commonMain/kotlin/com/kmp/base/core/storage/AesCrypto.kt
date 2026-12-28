package com.kmp.base.core.storage

import com.kmp.base.core.common.security.EncryptionKeyProvider

/**
 * Interface for AES encryption/decryption operations.
 * Unified to AES-GCM-256 across all platforms via cryptography-kotlin.
 * See [CommonAesCrypto] for implementation details.
 */
interface AesCrypto {
    suspend fun encrypt(plainText: String): String

    suspend fun decrypt(cipherText: String): String
}

/**
 * Factory function — returns the platform-optimal AES-GCM-256 implementation.
 * No longer uses expect/actual: cryptography-kotlin handles platform delegation internally.
 */
fun getPlatformAesCrypto(keyProvider: EncryptionKeyProvider): AesCrypto = CommonAesCrypto(keyProvider)
