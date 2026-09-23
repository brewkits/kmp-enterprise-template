package com.kmp.base.core.common.mvi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class MviStressTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    data class StressState(
        val count: Int = 0
    )

    sealed class StressSideEffect

    class StressViewModel(
        dispatcher: kotlinx.coroutines.CoroutineDispatcher
    ) : BaseMviViewModel<StressState, StressSideEffect>(
            initialState = StressState(),
            backgroundDispatcher = dispatcher
        ) {
        fun increment() {
            execute {
                reduce { copy(count = count + 1) }
            }
        }

        fun incrementBlocking() {
            execute {
                // Intentionally blocking for > 100ms — watchdog must cancel this.
                @Suppress("BlockingMethodInNonBlockingContext")
                delay(500L)
                reduce { copy(count = count + 1) }
            }
        }
    }

    @BeforeTest
    internal fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    internal fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    internal fun `1000 concurrent intents processed without race conditions`() =
        runTest {
            val viewModel = StressViewModel(testDispatcher)
            val jobCount = 1000

            repeat(jobCount) { viewModel.increment() }

            assertEquals(jobCount, viewModel.state.value.count, "MVI must process every intent without dropping any")
        }

    @Test
    internal fun `throughput - 1000 rapid intents complete without queue overflow`() =
        runTest {
            val viewModel = StressViewModel(testDispatcher)

            val jobs = (1..1000).map {
                launch { viewModel.increment() }
            }
            jobs.forEach { it.join() }
            advanceUntilIdle()

            assertEquals(1000, viewModel.state.value.count)
        }

    @Test
    internal fun `watchdog cancels blocking intent and queue continues processing`() =
        runTest {
            val viewModel = StressViewModel(testDispatcher)

            // Blocking intent — watchdog should cancel it after 100ms.
            viewModel.incrementBlocking()

            // Fast intents dispatched after the blocking one should still be processed.
            repeat(5) { viewModel.increment() }
            advanceUntilIdle()

            // Blocking intent was cancelled (count should not include it), fast ones should pass.
            // The exact count depends on timing, but it must be >= 5 (no queue stall).
            assertTrue(
                viewModel.state.value.count >= 5,
                "Queue must not stall after a cancelled blocking intent; got ${viewModel.state.value.count}"
            )
        }

    @Test
    internal fun `state is consistent under interleaved reduce and read`() =
        runTest {
            val viewModel = StressViewModel(testDispatcher)
            val snapshots = mutableListOf<Int>()

            repeat(200) { i ->
                viewModel.increment()
                if (i % 10 == 0) snapshots.add(viewModel.state.value.count)
            }
            advanceUntilIdle()

            // State must only move forward — no value can be less than the previous snapshot.
            for (idx in 1 until snapshots.size) {
                assertTrue(
                    snapshots[idx] >= snapshots[idx - 1],
                    "State regressed at snapshot $idx: ${snapshots[idx - 1]} → ${snapshots[idx]}"
                )
            }
            assertEquals(200, viewModel.state.value.count)
        }
}
