package com.kmp.base.core.database

import com.kmp.base.core.common.sync.OutboxDataSource
import com.kmp.base.core.common.sync.OutboxTask
import com.kmp.base.core.common.sync.OutboxWriter
import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.core.database.dao.OutboxDao
import com.kmp.base.core.database.entity.OutboxEntity
import kotlin.time.Clock

class RoomOutboxDataSource(
    private val outboxDao: OutboxDao
) : OutboxDataSource,
    OutboxWriter {
    override suspend fun replace(
        type: String,
        payload: String
    ) {
        outboxDao.deleteByType(type)
        outboxDao.insertTask(
            OutboxEntity(type = type, payload = payload, createdAt = Clock.System.now().toEpochMilliseconds())
        )
    }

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

    override suspend fun isPending(id: Long): Boolean = outboxDao.countById(id) > 0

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
