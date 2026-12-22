package com.kmp.base.core.common.worker

import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.core.common.sync.OutboxDataSource
import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.launch

/**
 * A simple thread-safe registry to provide dependencies to [Worker] instances.
 *
 * Background workers (like [AppSyncWorker]) are instantiated by class name by the
 * platform OS (WorkManager/BGTaskScheduler) and lack a shared DI context.
 *
 * This singleton is initialized in [AppModule] at startup.
 */
public object WorkerDependencies {
    private var _syncWorker: SyncWorker? = null
    private var _outboxDataSource: OutboxDataSource? = null

    // Completed by init(). Initialisation runs asynchronously after Koin starts (it opens the
    // database), and when the OS launches the app straight into a background task the worker
    // can run first: reading the properties then threw "not initialized", which on iOS is an
    // uncaught Kotlin exception and terminates the app.
    private val ready = kotlinx.coroutines.CompletableDeferred<Unit>()

    private val backgroundScope =
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)

    public val syncWorker: SyncWorker
        get() = _syncWorker ?: error("WorkerDependencies not initialized: syncWorker is null")

    public val outboxDataSource: OutboxDataSource
        get() = _outboxDataSource ?: error("WorkerDependencies not initialized: outboxDataSource is null")

    public fun init(
        syncWorker: SyncWorker,
        outboxDataSource: OutboxDataSource
    ) {
        _syncWorker = syncWorker
        _outboxDataSource = outboxDataSource
        ready.complete(Unit)
    }

    /** Suspends until [init] has run; `false` if it has not within [timeoutMs]. */
    public suspend fun awaitReady(timeoutMs: Long = READY_TIMEOUT_MS): Boolean {
        val result = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) { ready.await() }
        return result != null
    }

    /**
     * Entry point for the iOS BGAppRefreshTask: waits for initialisation, drains the outbox and
     * reports whether everything was sent. Never throws into Swift; cancel the returned job from
     * the task's expiration handler.
     */
    public fun startBackgroundSync(onCompletion: (Boolean) -> Unit): kotlinx.coroutines.Job =
        backgroundScope.launch {
            var success = false
            try {
                if (awaitReady()) {
                    success = syncWorker.performFullSync(outboxDataSource).isFullSuccess
                } else {
                    AppLogger.w("WorkerDependencies", "Background sync skipped: dependencies not ready in time")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception
            ) {
                AppLogger.e("WorkerDependencies", "Background sync failed", e)
            } finally {
                onCompletion(success)
            }
        }

    private const val READY_TIMEOUT_MS = 10_000L
}
