package com.kmp.base.core.common.worker

import dev.brewkits.kmpworkmanager.background.domain.BackgroundTaskScheduler
import dev.brewkits.kmpworkmanager.background.domain.enqueueOneTime
import dev.brewkits.kmpworkmanager.background.domain.enqueuePeriodic
import dev.brewkits.kmpworkmanager.background.domain.Constraints
import dev.brewkits.kmpworkmanager.background.domain.ExistingPolicy
import dev.brewkits.kmpworkmanager.background.domain.Worker
import dev.brewkits.kmpworkmanager.background.domain.WorkerEnvironment
import dev.brewkits.kmpworkmanager.background.domain.WorkerResult
import com.kmp.base.core.logger.AppLogger

/**
 * Background Worker implementation for reliable data synchronization.
 * Uses kmp-workmanager (dev.brewkits:kmpworkmanager).
 *
 * This worker processes the local Outbox DB and dispatches tasks to remote services.
 * It is hardened against data duplication by immediately deleting successful task IDs
 * before attempting any retries.
 */
public class AppSyncWorker : Worker {
    public override suspend fun doWork(
        input: String?,
        env: WorkerEnvironment
    ): WorkerResult {
        // A worker started with the process (no UI) can run before the asynchronous
        // initialisation of WorkerDependencies has finished; reading it then threw.
        if (!WorkerDependencies.awaitReady()) return WorkerResult.Failure("Dependencies not ready; will retry")
        return try {
            AppLogger.d(TAG, "🚀 Starting background data sync...")

            // 1. Resolve dependencies from the registry
            val syncWorker = WorkerDependencies.syncWorker
            val outboxDataSource = WorkerDependencies.outboxDataSource

            // 2. Send, delete what succeeded and schedule backed-off retries for what failed.
            //    The retry logic lives in SyncWorker.performFullSync so iOS gets it too.
            val result = syncWorker.performFullSync(outboxDataSource)

            if (result.isFullSuccess) {
                AppLogger.d(TAG, "✅ Background sync complete: ${result.succeededIds.size} task(s).")
                WorkerResult.Success("Sync complete: ${result.succeededIds.size} tasks")
            } else {
                AppLogger.w(TAG, "⚠️ ${result.failedIds.size} task(s) failed; retries scheduled with backoff.")
                WorkerResult.Failure("Partial success, retrying ${result.failedIds.size} failed tasks.")
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            AppLogger.e(TAG, "❌ Background sync failed with fatal error", e)
            WorkerResult.Failure("Sync failed: ${e.message}")
        }
    }

    public companion object {
        private const val TAG = "AppSyncWorker"
    }
}

/**
 * Extension to schedule a one-time sync task.
 * Call with the platform-provided [BackgroundTaskScheduler] instance.
 */
public suspend fun BackgroundTaskScheduler.scheduleDataSync() {
    enqueueOneTime(
        id = "data_sync",
        workerClassName = WORKER_CLASS_NAME,
        // The outbox can only be drained with connectivity; without this the task wakes,
        // fails every item and burns retry budget.
        constraints = Constraints(requiresNetwork = true)
    )
}

/**
 * Extension to schedule the periodic outbox synchronization.
 *
 * This used to call [enqueueOneTime] with the id `periodic_data_sync`, alongside a comment
 * guessing that "periodicity is handled by the scheduler based on the ID prefix". It is not:
 * the task ran exactly once and never repeated. kmpworkmanager 3.5.0 provides
 * [enqueuePeriodic] with a real [dev.brewkits.kmpworkmanager.background.domain.TaskTrigger.Periodic]
 * trigger, which is what actually produces recurring work.
 */
public suspend fun BackgroundTaskScheduler.schedulePeriodicDataSync(intervalMinutes: Long = 15L) {
    enqueuePeriodic(
        id = "periodic_data_sync",
        workerClassName = WORKER_CLASS_NAME,
        intervalMs = intervalMinutes * 60_000L,
        constraints = Constraints(requiresNetwork = true),
        // KEEP, not REPLACE: this is called on every app start, and REPLACE would reset the
        // interval each time so a frequently-opened app would never reach a periodic run.
        policy = ExistingPolicy.KEEP
    )
}

/**
 * Must match the name [AndroidWorkerFactory.createWorker] switches on, and the class name the
 * scheduler persists. Kept as a constant so the two cannot drift apart silently.
 */
public const val WORKER_CLASS_NAME: String = "AppSyncWorker"
