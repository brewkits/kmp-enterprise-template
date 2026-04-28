package com.kmp.base.core.common.worker

import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.core.common.sync.OutboxDataSource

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
    }
}
