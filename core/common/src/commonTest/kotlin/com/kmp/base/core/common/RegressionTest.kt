package com.kmp.base.core.common

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.repository.BaseRepository
import com.kmp.base.core.common.sync.OutboxDataSource
import com.kmp.base.core.common.sync.OutboxTask
import com.kmp.base.core.common.sync.OutboxTaskHandler
import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.core.network.NetworkResult
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class RegressionTest {
    private class Repository : BaseRepository(UnconfinedTestDispatcher()) {
        fun cacheFirst() =
            networkBoundResource<String, String>(
                query = { flowOf("cached") },
                fetch = { NetworkResult.Error(message = "offline") },
                saveFetchResult = {}
            )
    }

    @Test
    fun `cached data is shown even when the refresh fails`() =
        runTest {
            val results = Repository().cacheFirst().toList()

            assertEquals(DataResult.Success("cached"), results[1])
            assertIs<DataResult.Error>(results.last())
        }

    @Test
    fun `a throwing handler fails only its own task`() =
        runTest {
            val deleted = mutableListOf<Long>()
            val retried = mutableListOf<Long>()
            val pending = listOf("ok", "boom", "ok").mapIndexed { index, type -> OutboxTask(index + 1L, type, "") }
            val source = object : OutboxDataSource {
                override suspend fun getPendingTasks() = pending

                override suspend fun deleteByIds(ids: List<Long>) {
                    deleted += ids
                }

                override suspend fun scheduleRetry(
                    id: Long,
                    nextRetryAt: Long,
                    lastError: String?
                ) {
                    retried += id
                }
            }
            val handler = object : OutboxTaskHandler {
                override fun canHandle(task: OutboxTask) = true

                override suspend fun handle(task: OutboxTask): Boolean {
                    check(task.type == "ok") { "server said no" }
                    return true
                }
            }

            SyncWorker(listOf(handler), Json).performFullSync(source)

            assertEquals(listOf(1L, 3L), deleted)
            assertEquals(listOf(2L), retried)
        }
}
