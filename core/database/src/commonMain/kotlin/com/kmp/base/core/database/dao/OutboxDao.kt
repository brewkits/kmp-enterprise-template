package com.kmp.base.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.kmp.base.core.database.entity.OutboxEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for background task processing (Outbox Pattern).
 *
 * This DAO is used by [SyncWorker] to process pending operations in background.
 * Essential for offline-first and reliable persistence.
 */
// One function per query: splitting the table over several DAOs would only hide it.
@Suppress("TooManyFunctions")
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

    @Query("SELECT * FROM outbox WHERE type = :type ORDER BY createdAt ASC")
    suspend fun getByType(type: String): List<OutboxEntity>

    @Query("SELECT COUNT(*) FROM outbox WHERE id = :id")
    suspend fun countById(id: Long): Int

    @Query("UPDATE outbox SET payload = :payload WHERE id = :id")
    suspend fun updatePayload(
        id: Long,
        payload: String
    )

    @Query("DELETE FROM outbox WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    /**
     * Swaps task [id] for [replacement] in one step. Does nothing if the task is gone, so what is
     * written about it cannot outlive a sign-out that has just emptied the outbox.
     */
    @Transaction
    suspend fun replaceTask(
        id: Long,
        replacement: OutboxEntity
    ): Boolean {
        if (deleteById(id) == 0) return false
        insertTask(replacement)
        return true
    }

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
    @Query(
        "UPDATE outbox SET retryCount = retryCount + 1, nextRetryAt = :nextRetryAt, " +
            "lastError = :lastError WHERE id = :id"
    )
    suspend fun scheduleRetry(
        id: Long,
        nextRetryAt: Long,
        lastError: String?
    )
}
