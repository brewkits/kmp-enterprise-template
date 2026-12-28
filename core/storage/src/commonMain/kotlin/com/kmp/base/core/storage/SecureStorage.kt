package com.kmp.base.core.storage

/**
 * Interface for secure storage operations.
 * Provides encrypted storage for sensitive data like tokens, credentials, etc.
 *
 * Writes (`save*`) throw when the platform store fails, so a caller never proceeds believing a
 * value was stored. Reads return `null` on failure; `remove`/`clear` log and do not throw.
 */
interface SecureStorage {
    /**
     * Save a string value securely
     */
    suspend fun saveString(
        key: String,
        value: String
    )

    /**
     * Retrieve a string value
     */
    suspend fun getString(key: String): String?

    /**
     * Save a boolean value
     */
    suspend fun saveBoolean(
        key: String,
        value: Boolean
    )

    /**
     * Retrieve a boolean value
     */
    suspend fun getBoolean(key: String): Boolean?

    /**
     * Save a long value
     */
    suspend fun saveLong(
        key: String,
        value: Long
    )

    /**
     * Retrieve a long value
     */
    suspend fun getLong(key: String): Long?

    /**
     * Remove a value by key
     */
    suspend fun remove(key: String)

    /**
     * Clear all stored values
     */
    suspend fun clear()

    /**
     * Check if a key exists
     */
    suspend fun exists(key: String): Boolean
}

/** An integer is stored as a long, so an implementation has one number format to get right. */
suspend fun SecureStorage.saveInt(
    key: String,
    value: Int
) = saveLong(key, value.toLong())

/** Null when there is no value, or it does not fit an integer. */
suspend fun SecureStorage.getInt(key: String): Int? {
    val value = getLong(key)
    return value?.toInt()?.takeIf { it.toLong() == value }
}
