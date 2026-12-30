package com.kmp.base.core.common.security

/**
 * Enterprise Security: Interface for providing encryption keys.
 *
 * Moving this to core:common allows core:database and core:storage to share
 * the contract without creating a circular dependency.
 */
interface EncryptionKeyProvider {
    /**
     * Returns the 32-byte key used to encrypt the SQLCipher database file.
     */
    suspend fun getDatabaseKey(): ByteArray

    /**
     * Returns the 32-byte key used for field-level encryption via `AesCrypto`.
     *
     * This is deliberately a *different* key from [getDatabaseKey], derived from the same
     * hardware-backed master secret through HKDF with a distinct `info` label.
     * Whole-file database encryption and per-value encryption have very different exposure, and
     * with one shared key a weakness or leak in either would compromise the other.
     */
    suspend fun getFieldEncryptionKey(): ByteArray
}

/** Thrown when the stored database encryption key cannot be decoded. */
class DatabaseKeyCorruptedException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)
