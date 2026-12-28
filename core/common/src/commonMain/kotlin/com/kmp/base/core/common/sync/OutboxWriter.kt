package com.kmp.base.core.common.sync

/** Write side of the outbox. [SyncWorker] drains what is queued here. */
interface OutboxWriter {
    /** Queues a task, replacing any unsent task of the same [type]: only the latest value matters. */
    suspend fun replace(
        type: String,
        payload: String
    )
}
