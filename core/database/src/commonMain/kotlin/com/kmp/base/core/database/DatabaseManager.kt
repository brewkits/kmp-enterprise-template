package com.kmp.base.core.database

import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.kmp.base.core.common.security.EncryptionKeyProvider

/**
 * Manages the asynchronous initialization of the AppDatabase.
 *
 * This avoids blocking the Main Thread during app startup by moving the
 * encryption key retrieval and database building to a background thread.
 */
class DatabaseManager(
    private val factory: RoomDatabaseFactory,
    private val keyProvider: EncryptionKeyProvider,
    private val appScope: CoroutineScope,
    private val isProd: Boolean
) {
    private val _database = MutableStateFlow<AppDatabase?>(null)
    val databaseFlow: StateFlow<AppDatabase?> = _database.asStateFlow()

    private val attemptMutex = Mutex()

    // Started eagerly so the database is usually ready before anyone asks for it.
    private var attempt: Deferred<AppDatabase> = openAsync()

    private fun openAsync(): Deferred<AppDatabase> {
        // Own supervisor, so a failed open does not cancel the application scope.
        val supervisor = SupervisorJob(appScope.coroutineContext[Job])
        return appScope.async(supervisor) { open() }
    }

    private suspend fun open(): AppDatabase {
        val key = keyProvider.getDatabaseKey()
        var failedDb: AppDatabase? = null
        return try {
            val db = getAppDatabase(factory, key, isProd).also { failedDb = it }
            // Force connection verification immediately to catch decryption failures early
            db.userDao().getUserById("test_probe")
            _database.value = db
            db
        } catch (e: Throwable) {
            if (isDatabaseCorruptionError(e)) {
                com.kmp.base.core.logger.AppLogger
                    .e("DatabaseManager", "Database decryption failed or file corrupt. Purging and recreating database...", e)
                // Release the unusable instance (and any pooled connections) before its files go.
                failedDb?.close()
                factory.deleteDatabase()
                val db = getAppDatabase(factory, key, isProd)
                // Try again, let it throw if it fails now
                db.userDao().getUserById("test_probe")
                _database.value = db
                db
            } else {
                throw e
            }
        }
    }

    /**
     * Suspends until the database is initialized and returns the instance. A failed attempt
     * (for example a Keystore that is temporarily unavailable) is retried on the next call
     * instead of being cached for the lifetime of the process.
     */
    suspend fun getDatabase(): AppDatabase =
        attemptMutex
            .withLock {
                if (attempt.isCancelled) attempt = openAsync()
                attempt
            }.await()

    /**
     * Asks the open database and its file whether they are encrypted. Diagnostics only: waits
     * for the database like any other caller and reads no row.
     */
    suspend fun encryption(): DatabaseEncryption {
        val cipherVersion = getDatabase().cipherVersion()
        val head = factory.databaseFilePath()?.let { readFileHead(it, SQLITE_HEADER_BYTES) }
        return DatabaseEncryption(cipherVersion = cipherVersion, plaintextHeader = head?.let(::isPlaintextSqliteHeader))
    }

    private companion object {
        const val SQLITE_HEADER_BYTES = 16
    }
}
