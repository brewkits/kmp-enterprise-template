package com.kmp.base.push

import com.kmp.base.MapStorage
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationAskTest {
    private var now = 1_000L
    private val storage = MapStorage()
    private val ask = NotificationAsk(storage) { now }

    @Test
    fun notNowIsRespectedForTwoWeeks() =
        runTest {
            assertTrue(ask.mayAsk())
            ask.answered(false)
            assertFalse(ask.mayAsk())
            now += NotificationAsk.ASK_AGAIN_AFTER.inWholeMilliseconds
            assertTrue(ask.mayAsk())
        }

    @Test
    fun onceTheSystemHasAskedTheAppNeverDoesAgain() =
        runTest {
            ask.answered(true)
            now += NotificationAsk.ASK_AGAIN_AFTER.inWholeMilliseconds * 10
            assertFalse(ask.mayAsk())
        }
}
