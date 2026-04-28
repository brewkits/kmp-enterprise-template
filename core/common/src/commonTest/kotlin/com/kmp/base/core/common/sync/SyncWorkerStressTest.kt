package com.kmp.base.core.common.sync

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SyncWorkerStressTest {
    private class SuccessHandler : OutboxTaskHandler {
        override fun canHandle(task: OutboxTask): Boolean = true

        override suspend fun handle(task: OutboxTask): Boolean = true
    }

    @Test
    fun `all tasks succeed when handler always returns true`() =
        runTest {
            val syncWorker = SyncWorker(listOf(SuccessHandler()), Json)
            val tasks = List(20) { i -> OutboxTask(id = i.toLong(), type = "MSG", payload = "Payload $i") }

            val result = syncWorker.doWork(tasks)

            assertEquals(20, result.succeededIds.size)
            assertTrue(result.failedIds.isEmpty())
        }

    @Test
    fun `stress - partial failures are correctly partitioned`() =
        runTest {
            val handler = object : OutboxTaskHandler {
                override fun canHandle(task: OutboxTask): Boolean = true

                override suspend fun handle(task: OutboxTask): Boolean = task.id % 2 == 0L
            }
            val syncWorker = SyncWorker(listOf(handler), Json)
            val tasks = List(10) { i -> OutboxTask(id = i.toLong(), type = "MSG", payload = "") }

            val result = syncWorker.doWork(tasks)

            assertEquals(5, result.succeededIds.size)
            assertEquals(5, result.failedIds.size)
            assertTrue(result.succeededIds.all { it % 2 == 0L })
            assertTrue(result.failedIds.all { it % 2 != 0L })
        }
}
