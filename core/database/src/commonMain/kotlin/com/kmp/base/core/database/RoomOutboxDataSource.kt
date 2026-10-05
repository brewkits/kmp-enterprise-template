package com.kmp.base.core.database

import com.kmp.base.core.common.sync.OutboxDataSource
import com.kmp.base.core.common.sync.OutboxTask
import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.core.database.dao.OutboxDao
import kotlin.time.Clock

class RoomOutboxDataSource(
    private val outboxDao: OutboxDao
) : OutboxDataSource {
    override suspend fun getPendingTasks(): List<OutboxTask> {
        val nowMs = Clock.System.now().toEpochMilliseconds()
        return outboxDao.getPendingDueTasks(nowMs, SyncWorker.MAX_RETRIES).map { entity ->
            OutboxTask(
                id = entity.id,
                type = entity.type,
                payload = entity.payload,
                retryCount = entity.retryCount
            )
        }
    }

    override suspend fun deleteByIds(ids: List<Long>) {
        outboxDao.deleteByIds(ids)
    }

    override suspend fun scheduleRetry(
        id: Long,
        nextRetryAt: Long,
        lastError: String?
    ) {
        outboxDao.scheduleRetry(id, nextRetryAt, lastError)
    }
}
