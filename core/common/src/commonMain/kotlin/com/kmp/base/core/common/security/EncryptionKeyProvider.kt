package com.kmp.base.core.common.security

/**
 * Enterprise Security: Interface for providing encryption keys.
 *
 * Moving this to core:common allows core:database and core:storage to share
 * the contract without creating a circular dependency.
 */
interface EncryptionKeyProvider {
    /**
     * Returns the raw encryption key (32 bytes / 256-bit) for the database.
     */
    suspend fun getDatabaseKey(): ByteArray
}

/** Thrown when the stored database encryption key cannot be decoded. */
class DatabaseKeyCorruptedException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)
