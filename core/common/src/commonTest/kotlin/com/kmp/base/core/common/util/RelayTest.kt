package com.kmp.base.core.common.util

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.take

@OptIn(ExperimentalCoroutinesApi::class)
internal class RelayTest {
    @Test
    internal fun `dispatch should emit event to the flow`() =
        runTest {
            val relay = Relay<String>()
            val testData = "UI_ACTION_NAVIGATE"

            var received: String? = null
            val job = launch {
                received = relay.events.take(1).first()
            }

            // advanceUntilIdle ensures the collector coroutine has started before dispatch.
            // yield() is non-deterministic under StandardTestDispatcher.
            testScheduler.advanceUntilIdle()

            relay.dispatch(testData)

            job.join()
            assertEquals(testData, received)
        }
}
