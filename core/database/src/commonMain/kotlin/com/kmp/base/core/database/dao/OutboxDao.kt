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

    /** Returns all tasks due for retry (nextRetryAt <= nowMs), ordered by age (FIFO). */
    @Query("SELECT * FROM outbox WHERE nextRetryAt <= :nowMs ORDER BY createdAt ASC")
    suspend fun getPendingDueTasks(nowMs: Long): List<OutboxEntity>

    /** Observation stream for UI indicators (e.g. "Syncing..."). */
    @Query("SELECT COUNT(*) FROM outbox")
    fun getPendingTasksCount(): Flow<Int>

    /** Removes tasks after successful remote execution. */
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
