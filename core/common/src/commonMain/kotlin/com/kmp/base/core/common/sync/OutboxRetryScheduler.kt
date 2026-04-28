package com.kmp.base.core.common.sync

import kotlinx.datetime.Clock

/**
 * Computes exponential backoff retry timestamps for failed outbox tasks.
 *
 * Retry schedule:
 *  Attempt 1 →  30 seconds
 *  Attempt 2 →   2 minutes
 *  Attempt 3 →   5 minutes
 *  Attempt 4 →  15 minutes
 *  Attempt 5+ →  1 hour (capped)
 *
 * Usage in [AppSyncWorker]:
 * ```kotlin
 * val nextRetry = OutboxRetryScheduler.nextRetryAt(task.retryCount)
 * outboxDataSource.scheduleRetry(task.id, nextRetry, "network_error")
 * ```
 */
object OutboxRetryScheduler {
    private val BACKOFF_DELAYS_MS = longArrayOf(
        30_000L,        // 1st retry: 30 seconds
        120_000L,       // 2nd retry: 2 minutes
        300_000L,       // 3rd retry: 5 minutes
        900_000L,       // 4th retry: 15 minutes
        3_600_000L,     // 5th+ retry: 1 hour (cap)
    )

    /**
     * Returns the absolute epoch-ms at which [retryCount]-th retry should run.
     *
     * [retryCount] is the current count BEFORE incrementing (0 = first failure).
     * [nowMs] defaults to the current clock time; inject for deterministic tests.
     */
    fun nextRetryAt(
        retryCount: Int,
        nowMs: Long = Clock.System.now().toEpochMilliseconds(),
    ): Long {
        val delayMs = BACKOFF_DELAYS_MS.getOrElse(retryCount) { BACKOFF_DELAYS_MS.last() }
        return nowMs + delayMs
    }
}
