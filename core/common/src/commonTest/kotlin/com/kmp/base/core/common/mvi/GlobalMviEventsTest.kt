package com.kmp.base.core.common.mvi

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GlobalMviEventsTest {
    @Test
    fun `an event raised before anyone collects reaches the first collector`() =
        runTest {
            // The network layer raises Logout when the refresh token is rejected, which can
            // happen while no UI is collecting. It used to be dropped.
            GlobalMviEvents.emit(GlobalMviEvent.ShowSystemMessage("queued"))

            // first { } and not first(): other tests share this global bus and may have left
            // their own events queued. If ours had been dropped this would never complete.
            val received = GlobalMviEvents.events.first { it == GlobalMviEvent.ShowSystemMessage("queued") }
            assertEquals(GlobalMviEvent.ShowSystemMessage("queued"), received)
        }
}
