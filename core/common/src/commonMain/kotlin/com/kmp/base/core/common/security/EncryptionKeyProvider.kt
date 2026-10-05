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
     * hardware-backed master secret through HKDF with a distinct `info` label. Previously both
     * callers received the identical raw master key, so a weakness or leak in either use —
     * whole-file database encryption and per-value encryption have very different exposure —
     * compromised the other. Domain separation is what makes the two uses independent.
     */
    suspend fun getFieldEncryptionKey(): ByteArray
}

/** Thrown when the stored database encryption key cannot be decoded. */
class DatabaseKeyCorruptedException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)
