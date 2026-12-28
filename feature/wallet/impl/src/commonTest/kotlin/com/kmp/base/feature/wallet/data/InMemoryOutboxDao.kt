package com.kmp.base.feature.wallet.data

import com.kmp.base.core.database.dao.OutboxDao
import com.kmp.base.core.database.entity.OutboxEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The outbox table in a list, so the real queue and the real SyncWorker run without a database. */
class InMemoryOutboxDao : OutboxDao {
    val rows = MutableStateFlow<List<OutboxEntity>>(emptyList())
    var payloadUpdates = 0
        private set
    private var lastId = 0L

    private fun change(
        id: Long,
        edit: OutboxEntity.() -> OutboxEntity,
    ) = rows.update { list -> list.map { if (it.id == id) it.edit() else it } }

    override suspend fun insertTask(task: OutboxEntity): Long {
        val id = ++lastId
        rows.update { it + task.copy(id = id) }
        return id
    }

    override suspend fun getPendingDueTasks(
        nowMs: Long,
        maxRetries: Int,
    ) = rows.value.filter { it.nextRetryAt <= nowMs && it.retryCount < maxRetries }

    override fun getPendingTasksCount() = rows.map { it.size }

    override suspend fun deleteByType(type: String) = rows.update { list -> list.filter { it.type != type } }

    override fun observeByType(type: String) = rows.map { list -> list.filter { it.type == type } }

    override suspend fun getByType(type: String) = rows.value.filter { it.type == type }

    override suspend fun countById(id: Long) = rows.value.count { it.id == id }

    override suspend fun updatePayload(
        id: Long,
        payload: String,
    ) {
        payloadUpdates++
        change(id) { copy(payload = payload) }
    }

    override suspend fun deleteById(id: Long): Int {
        val found = countById(id)
        rows.update { list -> list.filter { it.id != id } }
        return found
    }

    override suspend fun makeDue(type: String) {
        val ofType = rows.value.filter { it.type == type }
        ofType.forEach { change(it.id) { copy(nextRetryAt = 0, retryCount = 0) } }
    }

    override suspend fun deleteAll() = rows.update { emptyList() }

    override suspend fun deleteByIds(ids: List<Long>) = rows.update { list -> list.filter { it.id !in ids } }

    override suspend fun scheduleRetry(
        id: Long,
        nextRetryAt: Long,
        lastError: String?,
    ) = change(id) { copy(retryCount = retryCount + 1, nextRetryAt = nextRetryAt, lastError = lastError) }
}
