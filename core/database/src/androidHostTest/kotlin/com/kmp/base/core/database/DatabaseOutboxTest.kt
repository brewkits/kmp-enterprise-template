package com.kmp.base.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kmp.base.core.database.dao.OutboxDao
import com.kmp.base.core.database.entity.OutboxEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class DatabaseOutboxTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: OutboxDao
    private lateinit var dataSource: RoomOutboxDataSource

    @Before
    fun setup() {
        db = Room
            .inMemoryDatabaseBuilder(
                ApplicationProvider.getApplicationContext(),
                AppDatabase::class.java
            ).allowMainThreadQueries()
            .build()
        dao = db.outboxDao()
        dataSource = RoomOutboxDataSource(dao)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `outbox - FIFO fetching ensures tasks are processed in order`() =
        runTest {
            val task1 = OutboxEntity(id = 0, type = "MSG", payload = "1", createdAt = 1000)
            val task2 = OutboxEntity(id = 0, type = "MSG", payload = "2", createdAt = 2000)

            dao.insertTask(task2) // Insert later task first
            dao.insertTask(task1)

            val pending = dataSource.getPendingTasks()

            assertEquals(2, pending.size)
            assertEquals("1", pending[0].payload, "First task should be the oldest (FIFO)")
            assertEquals("2", pending[1].payload)
        }

    @Test
    fun `outbox - replace keeps only the latest task of a type`() =
        runTest {
            dataSource.replace("TOKEN", "old")
            dataSource.replace("OTHER", "kept")
            dataSource.replace("TOKEN", "new")

            val pending = dataSource.getPendingTasks()

            assertEquals(listOf("kept", "new"), pending.map { it.payload }.sorted())
        }

    @Test
    fun `outbox - deletion by ids cleans up successful tasks`() =
        runTest {
            dao.insertTask(OutboxEntity(id = 1, type = "MSG", payload = "A"))
            dao.insertTask(OutboxEntity(id = 2, type = "MSG", payload = "B"))

            dataSource.deleteByIds(listOf(1))

            val remaining = dataSource.getPendingTasks()
            assertEquals(1, remaining.size)
            assertEquals(2, remaining[0].id)
        }

    @Test
    fun `outbox - scheduleRetry increments retry count and sets next retry time`() =
        runTest {
            dao.insertTask(OutboxEntity(id = 1, type = "MSG", payload = "A", retryCount = 0, nextRetryAt = 0L))

            // Schedule a retry far in the future — task should not be due yet
            dataSource.scheduleRetry(id = 1, nextRetryAt = Long.MAX_VALUE, lastError = "timeout")

            val notDueYet = dataSource.getPendingTasks()
            assertEquals(0, notDueYet.size, "Task scheduled in the future must not be returned")
        }

    @Test
    fun `outbox - task becomes due after nextRetryAt passes`() =
        runTest {
            dao.insertTask(OutboxEntity(id = 1, type = "MSG", payload = "A", retryCount = 0, nextRetryAt = 0L))

            // Schedule for the past (nextRetryAt = 0 = epoch) — immediately due
            dataSource.scheduleRetry(id = 1, nextRetryAt = 0L, lastError = "transient_error")

            val due = dataSource.getPendingTasks()
            assertEquals(1, due.size)
            assertEquals(1, due[0].retryCount, "retryCount must be incremented by scheduleRetry")
        }

    @Test
    fun `outbox - a task that exhausted its retries is parked and not deleted`() =
        runTest {
            dao.insertTask(
                com.kmp.base.core.database.entity.OutboxEntity(
                    type = "update_profile",
                    payload = "{}",
                    retryCount = com.kmp.base.core.common.sync.SyncWorker.MAX_RETRIES,
                    lastError = "sync_failed"
                )
            )

            kotlin.test.assertTrue(dataSource.getPendingTasks().isEmpty(), "parked task must not be re-sent")
            kotlin.test.assertEquals(1, dao.getPendingTasksCount().first(), "but it must still be in the outbox")
        }

    @Test
    fun `outbox - replacing a task that is gone writes nothing`() =
        runTest {
            val id = dao.insertTask(OutboxEntity(type = "A", payload = "1"))
            assertEquals(true, dao.replaceTask(id, OutboxEntity(type = "B", payload = "2")))
            assertEquals(listOf("2"), dao.getByType("B").map { it.payload })

            dao.deleteAll()
            assertEquals(false, dao.replaceTask(id, OutboxEntity(type = "B", payload = "3")))
            assertEquals(false, dataSource.isPending(id))
            assertEquals(0, dao.getPendingTasksCount().first())
        }
}
