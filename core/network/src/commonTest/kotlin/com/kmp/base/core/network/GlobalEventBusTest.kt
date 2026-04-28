package com.kmp.base.core.network

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
internal class GlobalEventBusTest {
    @Test
    internal fun `emit Logout event should be collected correctly`() =
        runTest {
            val eventBus = GlobalEventBus()
            val testEvent = GlobalEvent.Logout

            var collectedEvent: GlobalEvent? = null
            val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                collectedEvent = eventBus.events.first()
            }

            eventBus.emit(testEvent)

            assertEquals(GlobalEvent.Logout, collectedEvent)
            job.cancel()
        }

    @Test
    internal fun `emit Maintenance event should carry correct message`() =
        runTest {
            val eventBus = GlobalEventBus()
            val message = "System under maintenance"

            var collectedEvent: GlobalEvent? = null
            val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                collectedEvent = eventBus.events.first()
            }

            eventBus.emit(GlobalEvent.ShowSystemMaintenance(message))

            val result = collectedEvent as GlobalEvent.ShowSystemMaintenance
            assertEquals(message, result.message)
            job.cancel()
        }
}
