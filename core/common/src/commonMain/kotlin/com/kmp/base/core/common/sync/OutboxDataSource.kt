package com.kmp.base.core.common.sync

/**
 * Data abstraction for the Outbox pattern.
 *
 * Decouples [SyncWorker] from the concrete Room implementation, allowing
 * [core:common] to remain at the bottom of the dependency graph without
 * circular dependencies on [core:database].
 */
interface OutboxDataSource {
    /** Returns all tasks due for retry now (nextRetryAt has passed). */
    suspend fun getPendingTasks(): List<OutboxTask>

    /**
     * Whether task [id] is still in the outbox. Checked right before each task runs: the user may
     * have cancelled it, or signed out, since the list was read.
     */
    suspend fun isPending(id: Long): Boolean = true

    /** Removes tasks after successful remote execution. */
    suspend fun deleteByIds(ids: List<Long>)

    /**
     * Schedules a retry using exponential backoff.
     * Increments [OutboxTask.retryCount] and sets [nextRetryAt] computed by [OutboxRetryScheduler].
     */
    suspend fun scheduleRetry(
        id: Long,
        nextRetryAt: Long,
        lastError: String?
    )
}
