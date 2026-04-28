package com.kmp.base.core.storage

/**
 * Interface for secure storage operations.
 * Provides encrypted storage for sensitive data like tokens, credentials, etc.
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
     * Save an integer value
     */
    suspend fun saveInt(
        key: String,
        value: Int
    )

    /**
     * Retrieve an integer value
     */
    suspend fun getInt(key: String): Int?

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
