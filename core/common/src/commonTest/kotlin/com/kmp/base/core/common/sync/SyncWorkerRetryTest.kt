package com.kmp.base.core.common.sync

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The outbox holds the user's offline changes. A failed task must be retried with backoff,
 * and a task that keeps failing must never be deleted as if it had been sent.
 */
class SyncWorkerRetryTest {
    private class FakeOutbox(
        tasks: List<OutboxTask>
    ) : OutboxDataSource {
        val rows = tasks.associateBy { it.id }.toMutableMap()
        val retries = mutableListOf<Pair<Long, String?>>()

        override suspend fun getPendingTasks() = rows.values.toList()

        override suspend fun deleteByIds(ids: List<Long>) {
            ids.forEach { rows.remove(it) }
        }

        override suspend fun scheduleRetry(
            id: Long,
            nextRetryAt: Long,
            lastError: String?
        ) {
            retries += id to lastError
            rows[id]?.let { rows[id] = it.copy(retryCount = it.retryCount + 1) }
        }
    }

    private class ResultHandler(
        private val ok: Boolean
    ) : OutboxTaskHandler {
        override fun canHandle(task: OutboxTask) = true

        override suspend fun handle(task: OutboxTask) = ok
    }

    private fun worker(ok: Boolean) = SyncWorker(listOf(ResultHandler(ok)))

    @Test
    fun `a failed task is scheduled for retry instead of being re-sent on every run`() =
        runTest {
            // iOS drains the outbox through performFullSync, so scheduling the retry has to happen
            // there. Otherwise retryCount stays 0 and the task is re-sent, without backoff,
            // forever.
            val outbox = FakeOutbox(listOf(OutboxTask(1, "update_profile", "{}")))

            worker(ok = false).performFullSync(outbox)

            assertEquals(listOf(1L), outbox.retries.map { it.first })
            assertEquals(1, outbox.rows.getValue(1).retryCount)
        }

    @Test
    fun `a task that exhausted its retries is kept and not deleted as if it had been sent`() =
        runTest {
            val outbox = FakeOutbox(listOf(OutboxTask(7, "update_profile", "{}", retryCount = SyncWorker.MAX_RETRIES)))

            val result = worker(ok = true).performFullSync(outbox)

            assertTrue(7L in outbox.rows, "the user's unsent change was discarded")
            assertTrue(result.succeededIds.isEmpty())
        }

    @Test
    fun `succeeded tasks are removed`() =
        runTest {
            val outbox = FakeOutbox(listOf(OutboxTask(3, "update_profile", "{}")))

            worker(ok = true).performFullSync(outbox)

            assertTrue(outbox.rows.isEmpty())
            assertTrue(outbox.retries.isEmpty())
        }

    @Test
    fun `a task nothing can send stays in the outbox`() =
        runTest {
            val outbox = FakeOutbox(listOf(OutboxTask(4, "from_a_newer_version", "{}")))

            SyncWorker(emptyList()).performFullSync(outbox)

            assertTrue(4L in outbox.rows)
            assertEquals(1, outbox.retries.size)
        }

    @Test
    fun `a task that hangs is given up for now and does not block the next one`() =
        runTest {
            val stuckFirst = object : OutboxTaskHandler {
                override fun canHandle(task: OutboxTask) = true

                override suspend fun handle(task: OutboxTask): Boolean {
                    if (task.id == 1L) kotlinx.coroutines.awaitCancellation()
                    return true
                }
            }
            val outbox = FakeOutbox(listOf(OutboxTask(1, "a", "{}"), OutboxTask(2, "b", "{}")))

            val result = SyncWorker(listOf(stuckFirst)).performFullSync(outbox)

            assertEquals(listOf(2L), result.succeededIds)
            assertEquals(setOf(1L), outbox.rows.keys)
        }

    @Test
    fun `nothing to send is a success`() = runTest { assertTrue(worker(ok = true).doWork().isFullSuccess) }
}
