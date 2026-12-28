package com.kmp.base.core.database

/**
 * Converting an existing unencrypted database to an encrypted one failed. The original file is
 * left untouched, so this is never treated as corruption (see [isDatabaseCorruptionError]): the
 * conversion is retried on the next launch instead of the data being deleted.
 */
class DatabaseEncryptionMigrationException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

/**
 * The database file is encrypted, but not with the key this device has — typically a backup
 * restored onto a new device, where the device-only Keychain key does not exist. The contents
 * can never be decrypted, so this IS classified as unrecoverable (see [isDatabaseCorruptionError])
 * and the database is recreated, rather than the app failing on every launch.
 */
class DatabaseKeyMismatchException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)
