package com.kmp.base.core.database

import androidx.room.RoomDatabase

/**
 * Provides a platform-specific Room database builder, pre-configured with
 * the encryption driver appropriate for each platform.
 */
interface RoomDatabaseFactory {
    /**
     * @param encryptionKey 32-byte AES-256 key derived from EncryptionKeyProvider.
     *                      Passed in so the factory can configure the encrypted driver
     *                      without needing a suspend call inside createBuilder().
     */
    fun createBuilder(
        encryptionKey: ByteArray,
        isProd: Boolean
    ): RoomDatabase.Builder<AppDatabase>

    /**
     * Deletes all database files (main + WAL + SHM sidecar files) on disk.
     *
     * Called by [getAppDatabase] when the database cannot be opened due to decryption
     * failure or file corruption — for example, when the OS rotates the hardware-backed
     * key after a biometric change (iOS Face ID/Touch ID update) or a major Android OS
     * upgrade. After this call, [createBuilder] will create a fresh empty database.
     *
     * **Side-effect:** All locally-stored user data is permanently lost. The caller is
     * responsible for clearing the user session and redirecting to the login screen.
     */
    fun deleteDatabase()

    /**
     * Absolute path of the main database file, or null when the factory cannot tell. Read by
     * diagnostics only, which look at the file's first bytes to show that it is encrypted.
     */
    fun databaseFilePath(): String? = null
}
