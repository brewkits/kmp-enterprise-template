package com.kmp.base.worker

import com.kmp.base.core.common.worker.AppSyncWorker
import com.kmp.base.core.common.worker.WORKER_CLASS_NAME
import dev.brewkits.kmpworkmanager.background.domain.AndroidWorker
import dev.brewkits.kmpworkmanager.background.domain.AndroidWorkerFactory
import dev.brewkits.kmpworkmanager.background.domain.WorkerEnvironment
import dev.brewkits.kmpworkmanager.background.domain.WorkerResult

/**
 * Bridges the shared [AppSyncWorker] (commonMain, implements `Worker`) to the Android-specific
 * [AndroidWorker] interface that kmpworkmanager's factory must return.
 *
 * `AndroidWorker : Worker` with an identical `doWork` signature, so this is pure delegation —
 * no sync logic lives here, and commonMain needs no Android-only types.
 */
internal class AndroidSyncWorkerAdapter : AndroidWorker {
    private val delegate = AppSyncWorker()

    override suspend fun doWork(
        input: String?,
        env: WorkerEnvironment
    ): WorkerResult = delegate.doWork(input, env)
}

/**
 * Resolves worker class names coming back from the scheduler.
 *
 * Returning `null` for unknown names is the contract: it tells kmpworkmanager this factory does
 * not handle that worker, rather than throwing.
 */
internal class AppWorkerFactory : AndroidWorkerFactory {
    override fun createWorker(workerClassName: String): AndroidWorker? =
        when (workerClassName) {
            WORKER_CLASS_NAME -> AndroidSyncWorkerAdapter()
            else -> null
        }
}
