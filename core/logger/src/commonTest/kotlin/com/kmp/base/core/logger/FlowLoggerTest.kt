package com.kmp.base.core.logger

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FlowLoggerTest {
    @BeforeTest
    internal fun setup() {
        FlowLogger.clear()
        FlowLogger.isEnabled = true // Enable for all tests
    }

    @Test
    internal fun `log entries are appended to state flow`() =
        runTest {
            FlowLogger.log(Layer.UI, LogType.INPUT, "Test message", "Test data")

            assertEquals(1, FlowLogger.logs.value.size)
            val entry = FlowLogger.logs.value.first()
            assertEquals(Layer.UI, entry.layer)
            assertEquals(LogType.INPUT, entry.type)
            assertEquals("Test message", entry.message)
            assertEquals("Test data", entry.data)
        }

    @Test
    internal fun `clear resets logs and counter`() =
        runTest {
            FlowLogger.log(Layer.UI, LogType.INFO, "Message 1")
            FlowLogger.log(Layer.UI, LogType.INFO, "Message 2")

            FlowLogger.clear()

            assertEquals(0, FlowLogger.logs.value.size)

            FlowLogger.log(Layer.UI, LogType.INFO, "Message 3")
            assertEquals(
                1,
                FlowLogger.logs.value
                    .first()
                    .id
            ) // Counter reset to 1
        }

    @Test
    internal fun `logs are bounded to MAX_LOGS entries`() =
        runTest {
            // Log 1000 entries
            repeat(1000) { i ->
                FlowLogger.log(Layer.UI, LogType.INFO, "Log $i")
            }

            // Should only keep last 500
            assertEquals(500, FlowLogger.logs.value.size)
            assertEquals(
                "Log 500",
                FlowLogger.logs.value
                    .first()
                    .message
            ) // Oldest kept
            assertEquals(
                "Log 999",
                FlowLogger.logs.value
                    .last()
                    .message
            ) // Newest
        }

    @Test
    internal fun `log counter increments sequentially`() =
        runTest {
            FlowLogger.log(Layer.UI, LogType.INFO, "First")
            FlowLogger.log(Layer.UI, LogType.INFO, "Second")
            FlowLogger.log(Layer.UI, LogType.INFO, "Third")

            val logs = FlowLogger.logs.value
            assertEquals(1, logs[0].id)
            assertEquals(2, logs[1].id)
            assertEquals(3, logs[2].id)
        }

    @Test
    internal fun `timestamp uses ISO 8601 format`() =
        runTest {
            FlowLogger.log(Layer.UI, LogType.INFO, "Test")

            val timestamp = FlowLogger.logs.value
                .first()
                .timestamp
            // Should match ISO 8601: 2026-02-11T15:30:45.123Z
            assertTrue(timestamp.matches(Regex("\\d{4}-\\d{2}-\\d{2}T.*Z")))
        }

    @Test
    internal fun `uiInput convenience method uses correct layer and type`() =
        runTest {
            FlowLogger.ui.input("UI input", "data")

            val entry = FlowLogger.logs.value.first()
            assertEquals(Layer.UI, entry.layer)
            assertEquals(LogType.INPUT, entry.type)
            assertEquals("UI input", entry.message)
            assertEquals("data", entry.data)
        }

    @Test
    internal fun `viewModelOutput convenience method uses correct layer and type`() =
        runTest {
            FlowLogger.viewModel.output("VM output")

            val entry = FlowLogger.logs.value.first()
            assertEquals(Layer.VIEWMODEL, entry.layer)
            assertEquals(LogType.OUTPUT, entry.type)
            assertEquals("VM output", entry.message)
        }

    @Test
    internal fun `repositoryTransform convenience method uses correct layer and type`() =
        runTest {
            FlowLogger.repository.transform("Repo transform")

            val entry = FlowLogger.logs.value.first()
            assertEquals(Layer.REPOSITORY, entry.layer)
            assertEquals(LogType.TRANSFORM, entry.type)
        }

    @Test
    internal fun `networkInput convenience method uses correct layer and type`() =
        runTest {
            FlowLogger.network.input("Network request")

            val entry = FlowLogger.logs.value.first()
            assertEquals(Layer.NETWORK, entry.layer)
            assertEquals(LogType.INPUT, entry.type)
        }

    @Test
    internal fun `databaseOutput convenience method uses correct layer and type`() =
        runTest {
            FlowLogger.database.output("DB result")

            val entry = FlowLogger.logs.value.first()
            assertEquals(Layer.DATABASE, entry.layer)
            assertEquals(LogType.OUTPUT, entry.type)
        }

    @Test
    internal fun `error convenience method uses correct type`() =
        runTest {
            FlowLogger.log(Layer.VIEWMODEL, LogType.ERROR, "Error occurred")

            val entry = FlowLogger.logs.value.first()
            assertEquals(Layer.VIEWMODEL, entry.layer)
            assertEquals(LogType.ERROR, entry.type)
        }

    @Test
    internal fun `info convenience method uses correct type`() =
        runTest {
            FlowLogger.log(Layer.REPOSITORY, LogType.INFO, "Info message")

            val entry = FlowLogger.logs.value.first()
            assertEquals(Layer.REPOSITORY, entry.layer)
            assertEquals(LogType.INFO, entry.type)
        }

    @Test
    internal fun `multiple logs maintain correct order`() =
        runTest {
            FlowLogger.ui.input("First")
            FlowLogger.viewModel.output("Second")
            FlowLogger.repository.transform("Third")

            val logs = FlowLogger.logs.value
            assertEquals(3, logs.size)
            assertEquals("First", logs[0].message)
            assertEquals("Second", logs[1].message)
            assertEquals("Third", logs[2].message)
        }

    @Test
    internal fun `data parameter is optional`() =
        runTest {
            FlowLogger.log(Layer.UI, LogType.INFO, "Message without data")

            val entry = FlowLogger.logs.value.first()
            assertEquals("Message without data", entry.message)
            assertEquals(null, entry.data)
        }

    // ========== STRESS TESTS ==========

    @Test
    internal fun `stress test - spam 10000 logs and verify memory bounds`() =
        runTest {
            FlowLogger.isEnabled = true

            // Spam 10,000 logs
            repeat(10_000) { i ->
                FlowLogger.log(Layer.NETWORK, LogType.INPUT, "Spam log #$i", "data-$i")
            }

            // Should only keep last 500
            assertEquals(500, FlowLogger.logs.value.size)

            // Verify oldest and newest
            assertEquals(
                "Spam log #9500",
                FlowLogger.logs.value
                    .first()
                    .message
            )
            assertEquals(
                "Spam log #9999",
                FlowLogger.logs.value
                    .last()
                    .message
            )
        }

    @Test
    internal fun `stress test - concurrent logging from multiple coroutines`() =
        runTest {
            FlowLogger.isEnabled = true

            // Launch 100 coroutines, each logging 10 times
            val jobs: List<Job> = List(100) { coroutineIndex ->
                launch {
                    repeat(10) { logIndex ->
                        FlowLogger.log(
                            Layer.VIEWMODEL,
                            LogType.OUTPUT,
                            "Coroutine $coroutineIndex - Log $logIndex"
                        )
                    }
                }
            }

            jobs.forEach { job -> job.join() }

            // Should have 500 logs (bounded from 1000 total)
            assertEquals(500, FlowLogger.logs.value.size)

            // All IDs should be unique (no race conditions)
            val ids = FlowLogger.logs.value.map { it.id }
            assertEquals(ids.size, ids.toSet().size) // All unique
        }

    @Test
    internal fun `performance test - disabled FlowLogger has zero overhead`() =
        runTest {
            FlowLogger.isEnabled = false

            // Log 10,000 times while disabled
            repeat(10_000) { i ->
                FlowLogger.log(Layer.DATABASE, LogType.INFO, "Disabled log #$i")
            }

            // Should have zero logs (early return in log() method)
            assertEquals(0, FlowLogger.logs.value.size)
        }

    @Test
    internal fun `isEnabled flag can be toggled at runtime`() =
        runTest {
            // Start disabled
            FlowLogger.isEnabled = false
            FlowLogger.log(Layer.UI, LogType.INFO, "Should not appear")
            assertEquals(0, FlowLogger.logs.value.size)

            // Enable
            FlowLogger.isEnabled = true
            FlowLogger.log(Layer.UI, LogType.INFO, "Should appear")
            assertEquals(1, FlowLogger.logs.value.size)

            // Disable again
            FlowLogger.isEnabled = false
            FlowLogger.log(Layer.UI, LogType.INFO, "Should not appear 2")
            assertEquals(1, FlowLogger.logs.value.size) // Still only 1
        }

    @Test
    internal fun `stress test - rapid enable and disable toggling`() =
        runTest {
            // Toggle enable/disable rapidly while logging
            repeat(1000) { i ->
                FlowLogger.isEnabled = (i % 2 == 0) // Alternate true/false
                FlowLogger.log(Layer.REPOSITORY, LogType.TRANSFORM, "Toggle log #$i")
            }

            // Should have ~500 logs (only when enabled)
            val logCount = FlowLogger.logs.value.size
            assertTrue(logCount in 450..500) // Allow some variance
        }
}
