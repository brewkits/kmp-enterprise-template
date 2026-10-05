package com.kmp.base.core.database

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

    private val initDeferred: Deferred<AppDatabase> = appScope.async(
        kotlinx.coroutines.SupervisorJob(appScope.coroutineContext[kotlinx.coroutines.Job])
    ) {
        val key = keyProvider.getDatabaseKey()
        var failedDb: AppDatabase? = null
        try {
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
     * Suspends until the database is initialized and returns the instance.
     */
    suspend fun getDatabase(): AppDatabase = initDeferred.await()
}
