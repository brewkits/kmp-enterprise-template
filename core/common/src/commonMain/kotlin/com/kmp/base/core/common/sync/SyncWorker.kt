package com.kmp.base.core.common.sync

import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * The result of a [SyncWorker.doWork] run.
 *
 * The caller MUST immediately remove [succeededIds] from the outbox DB.
 * Only [failedIds] should be scheduled for retry — never re-run succeeded tasks.
 */
data class SyncResult(
    val succeededIds: List<Long>,
    val failedIds: List<Long>,
) {
    /** True only if every task succeeded and there is nothing to retry. */
    val isFullSuccess: Boolean get() = failedIds.isEmpty()

    /** True if at least one task succeeded (useful for optimistic UI updates). */
    val hasPartialSuccess: Boolean get() = succeededIds.isNotEmpty()
}

/**
 * Interface for feature-specific outbox task handlers.
 * Implementation should be provided by feature modules and injected via DI.
 *
 * Contract:
 * - [canHandle] returns true if this handler owns the given task type.
 * - [handle] executes the operation AND deletes/marks the task DONE in DB on success.
 *   On failure, it must NOT delete the task — the worker will add it to [SyncResult.failedIds].
 */
interface OutboxTaskHandler {
    /**
     * Returns true if this handler is responsible for [task].
     * Called BEFORE [handle] — prevents false-returns from leaking to unrelated handlers.
     */
    fun canHandle(task: OutboxTask): Boolean

    /**
     * Executes and cleans up [task] from the DB on success.
     * @return true on success (task deleted), false on recoverable failure (task kept for retry).
     */
    suspend fun handle(task: OutboxTask): Boolean
}

/**
 * Outbox-pattern background synchronization worker.
 *
 * Processes queued tasks from the local outbox table and dispatches them
 * to the appropriate repository handler.
 *
 * ## Fix: SyncResult replaces Boolean return
 *
 * The original `doWork(): Boolean` was "All-or-Nothing": if task 10/10 failed,
 * the caller would retry ALL 10 tasks, meaning tasks 1-9 would execute again.
 * Without server-side idempotency keys (or after key expiry), this causes:
 *  - Duplicate messages sent
 *  - Duplicate financial transactions
 *  - Double writes to remote DB
 *
 * Now [doWork] returns [SyncResult] with explicit [SyncResult.succeededIds] and
 * [SyncResult.failedIds]. The caller (WorkManager/AppWorker) MUST immediately delete
 * succeeded tasks from the outbox DB before scheduling a retry for failed ones.
 *
 * ## OutboxTaskHandler contract
 * [OutboxTaskHandler.handle] is responsible for:
 *  1. Executing the domain operation (send message, sync payment, etc.)
 *  2. Deleting or marking the task as DONE in the DB on success.
 *  3. NOT deleting the task on failure — [SyncWorker] handles retry scheduling.
 *
 * ## iOS Background Sync Limitations
 * BGProcessingTask is only granted when charging + backgrounded, with ~30s max.
 * Production workaround: supplement with APNs Silent Push (content-available:1) to
 * wake the app and call [doWork] immediately when server has new data.
 * See `core/notifications` for the push handler infrastructure.
 *
 * **No CocoaPods required**: kmpworkmanager ships a pre-built XCFramework.
 *
 * ## 📱 Production Workaround for iOS Background Limitations
 *
 * iOS BGProcessingTask is unreliable for time-sensitive sync (triggered only when
 * plugged in, delayed 5–15 min by OS heuristics). Do NOT rely on it alone.
 *
 * **Recommended Production Strategy — Silent Push + SyncWorker:**
 * 1. When the server has new data, send an APNs Silent Push (content-available: 1).
 * 2. iOS wakes the app for ~30 seconds in background.
 * 3. In your UNNotificationServiceExtension or AppDelegate.application(_:didReceiveRemoteNotification:),
 *    call SyncWorker.doWork() immediately.
 * 4. Result: near-real-time sync on iOS without waiting for BGProcessingTask.
 *
 * See `core/notifications` module for the push notification handler infrastructure.
 */
class SyncWorker(
    private val handlers: List<OutboxTaskHandler>,
    private val json: Json
) {
    // The periodic worker and an immediate drain must not send the same task twice.
    private val drainLock = Mutex()

    /**
     * High-level entry point. Drains the outbox: deletes what was sent and schedules a
     * backed-off retry for what failed.
     * Shared by both platforms (Android's AppSyncWorker and iOS's BackgroundSyncManager), so
     * retry handling cannot diverge between them again: iOS used to skip it, leaving retryCount
     * at 0 and re-sending failed tasks on every run with no backoff.
     */
    suspend fun performFullSync(dataSource: OutboxDataSource): SyncResult = drainLock.withLock { drain(dataSource) }

    // Each outcome is recorded as soon as it is known: a later failure, or the OS cancelling the
    // run, must not leave already-sent tasks in the outbox to be sent again.
    private suspend fun drain(dataSource: OutboxDataSource): SyncResult {
        val succeeded = mutableListOf<Long>()
        val failed = mutableListOf<Long>()
        dataSource.getPendingTasks().forEach { task ->
            val result = doWork(listOf(task))
            if (result.succeededIds.isNotEmpty()) dataSource.deleteByIds(result.succeededIds)
            if (result.failedIds.isNotEmpty()) {
                dataSource.scheduleRetry(task.id, OutboxRetryScheduler.nextRetryAt(task.retryCount), "sync_failed")
            }
            succeeded += result.succeededIds
            failed += result.failedIds
        }
        return SyncResult(succeededIds = succeeded, failedIds = failed)
    }

    /**
     * Non-suspend bridge for iOS [BackgroundSyncManager].
     * Starts the sync process in a background thread and returns the [Job].
     */
    fun startBackgroundSync(
        dataSource: OutboxDataSource,
        onCompletion: (SyncResult) -> Unit
    ): kotlinx.coroutines.Job {
        // Using GlobalScope is acceptable here as it's a short-lived background task
        // triggered by the OS, and we return the Job for lifecycle management.
        @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
        return kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.Default) {
            // iOS must always be told the task finished, including after a failure or when the
            // OS expires the task, or it penalises the app's future background time.
            var result = SyncResult(succeededIds = emptyList(), failedIds = listOf(UNKNOWN_TASK_ID))
            try {
                result = performFullSync(dataSource)
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception
            ) {
                AppLogger.e(TAG, "Background sync failed", e)
            } finally {
                onCompletion(result)
            }
        }
    }

    /**
     * Process all pending outbox tasks.
...
     *
     * @return [SyncResult] — caller must delete [SyncResult.succeededIds] from DB immediately,
     * then schedule retry only for [SyncResult.failedIds].
     * Never retry succeeded tasks regardless of overall result.
     */
    suspend fun doWork(pendingTasks: List<OutboxTask> = emptyList()): SyncResult {
        if (pendingTasks.isEmpty()) {
            AppLogger.d(TAG, "No pending tasks — sync complete.")
            return SyncResult(succeededIds = emptyList(), failedIds = emptyList())
        }

        AppLogger.d(TAG, "Starting sync for ${pendingTasks.size} task(s).")
        val succeededIds = mutableListOf<Long>()
        val failedIds = mutableListOf<Long>()

        for (task in pendingTasks) {
            if (task.retryCount >= MAX_RETRIES) {
                // Parked: neither sent nor deleted. It used to be reported as a success, so the
                // caller deleted the user's unsent change. It stays in the outbox (with its
                // lastError) for diagnosis or a manual retry; data sources exclude it from the
                // due list.
                AppLogger.e(
                    TAG,
                    "Task id=${task.id} type=${task.type} exhausted $MAX_RETRIES retries — parked, not sent."
                )
                continue
            }
            // iOS BGProcessingTask has a hard ~30s wall clock limit.
            // Checking here ensures we exit cleanly between tasks rather than being
            // killed mid-write, which could leave the DB in a partially-updated state.
            currentCoroutineContext().ensureActive()

            val success = kotlinx.coroutines.withTimeoutOrNull(30_000L) { processTask(task) }
                ?: run {
                    AppLogger.e(TAG, "Task id=${task.id} type=${task.type} timed out after 30s — treating as failure.")
                    false
                }
            if (success) {
                succeededIds.add(task.id)
            } else {
                failedIds.add(task.id)
                AppLogger.w(TAG, "Task failed: type=${task.type} id=${task.id} — will retry.")
            }
        }

        AppLogger.d(
            TAG,
            "Sync finished. succeeded=${succeededIds.size}, failed=${failedIds.size}. " +
                "Caller must delete succeededIds=$succeededIds from outbox DB immediately."
        )
        return SyncResult(succeededIds = succeededIds, failedIds = failedIds)
    }

    /**
     * Route a single outbox task to its handler.
     * @return true if handled successfully, false on error or unknown type.
     */
    private suspend fun processTask(task: OutboxTask): Boolean {
        AppLogger.d(TAG, "Processing task type=${task.type} id=${task.id} (Attempt ${task.retryCount + 1})")

        val handler = handlers.find { it.canHandle(task) }
        if (handler == null) {
            AppLogger.w(TAG, "No handler registered for task type '${task.type}' — skipping id=${task.id}")
            return false
        }
        return try {
            handler.handle(task)
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            AppLogger.e(TAG, "Handler for task type '${task.type}' failed, id=${task.id}", e)
            false
        }
    }

    companion object {
        private const val UNKNOWN_TASK_ID = -1L
        const val TAG = "SyncWorker"

        /** Attempts after which a task is parked (kept, no longer retried) instead of re-sent. */
        const val MAX_RETRIES = 5
    }
}

/**
 * Lightweight representation of an outbox task passed to [SyncWorker].
 * Maps directly from your Room OutboxEntity when you wire up the DB layer.
 */
data class OutboxTask(
    val id: Long,
    val type: String,
    val payload: String,
    val retryCount: Int = 0
)
