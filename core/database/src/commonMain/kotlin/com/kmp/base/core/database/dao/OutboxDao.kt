package com.kmp.base.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kmp.base.core.database.entity.OutboxEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for background task processing (Outbox Pattern).
 *
 * This DAO is used by [SyncWorker] to process pending operations in background.
 * Essential for offline-first and reliable persistence.
 */
@Dao
interface OutboxDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: OutboxEntity): Long

    /**
     * Tasks due for (re)try (nextRetryAt <= nowMs), oldest first (FIFO), excluding parked tasks
     * that exhausted [maxRetries]: those are kept in the table, never deleted.
     */
    @Query("SELECT * FROM outbox WHERE nextRetryAt <= :nowMs AND retryCount < :maxRetries ORDER BY createdAt ASC")
    suspend fun getPendingDueTasks(
        nowMs: Long,
        maxRetries: Int
    ): List<OutboxEntity>

    /** Observation stream for UI indicators (e.g. "Syncing..."). */
    @Query("SELECT COUNT(*) FROM outbox")
    fun getPendingTasksCount(): Flow<Int>

    @Query("DELETE FROM outbox WHERE type = :type")
    suspend fun deleteByType(type: String)

    /** Every task of one [type], parked ones included, oldest first: for "waiting to send" UI. */
    @Query("SELECT * FROM outbox WHERE type = :type ORDER BY createdAt ASC")
    fun observeByType(type: String): Flow<List<OutboxEntity>>

    /**
     * Makes every task of [type] due now, with a fresh retry budget: for when the user asks, or
     * the network is known to be back. Parked tasks of that type become sendable again.
     */
    @Query("UPDATE outbox SET nextRetryAt = 0, retryCount = 0 WHERE type = :type")
    suspend fun makeDue(type: String)

    /** Removes tasks after successful remote execution. */
    @Query("DELETE FROM outbox")
    suspend fun deleteAll()

    @Query("DELETE FROM outbox WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /** Schedules a retry with exponential backoff. Increments retryCount and sets nextRetryAt. */
    @Query("UPDATE outbox SET retryCount = retryCount + 1, nextRetryAt = :nextRetryAt, lastError = :lastError WHERE id = :id")
    suspend fun scheduleRetry(
        id: Long,
        nextRetryAt: Long,
        lastError: String?
    )
}
