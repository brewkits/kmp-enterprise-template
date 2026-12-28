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

    @Test
    fun `queued events dispatched while nobody collects reach the next collector`() =
        runTest {
            // e.g. a navigation command issued during an Activity recreation, or before the
            // NavHost has started collecting. A replay-0 SharedFlow silently drops these.
            val relay = Relay<String>(queueWhileInactive = true)
            relay.dispatch("navigate-home")

            val received = kotlinx.coroutines.withTimeoutOrNull(1_000) { relay.events.first() }

            kotlin.test.assertEquals("navigate-home", received, "event was dropped")
        }

    @Test
    fun `events are still multicast to every active collector`() =
        runTest {
            val relay = Relay<String>(queueWhileInactive = true)
            val a = mutableListOf<String>()
            val b = mutableListOf<String>()
            val unconfined = kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)
            val jobA = launch(unconfined) { relay.events.collect { a += it } }
            val jobB = launch(unconfined) { relay.events.collect { b += it } }

            relay.dispatch("logout")

            kotlin.test.assertEquals(listOf("logout"), a)
            kotlin.test.assertEquals(listOf("logout"), b)
            jobA.cancel()
            jobB.cancel()
        }

    @Test
    fun `by default an event with no collector is dropped and never delivered late`() =
        runTest {
            // GlobalMviEvents relies on this: a stale "logout" must not reach a later session.
            val relay = Relay<String>()
            relay.dispatch("logout")

            kotlin.test.assertNull(kotlinx.coroutines.withTimeoutOrNull(1_000) { relay.events.first() })
        }
}
