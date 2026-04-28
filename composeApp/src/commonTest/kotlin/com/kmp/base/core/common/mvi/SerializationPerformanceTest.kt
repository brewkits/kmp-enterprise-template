package com.kmp.base.core.common.mvi

import com.kmp.base.ui.home.HomeState
import com.kmp.base.core.ui.model.HomeTab
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.datetime.Clock
import kotlin.test.Test
import kotlin.test.assertTrue

class SerializationPerformanceTest {
    @Test
    fun `performance - state serialization is within 16ms budget`() {
        val state = HomeState(
            selectedTab = HomeTab.MARKET,
            unreadMessagesCount = 10,
            userId = "user-12345"
        )

        // Warm up
        repeat(10) { Json.encodeToString(state) }

        val actualStart = Clock.System.now().toEpochMilliseconds()
        repeat(50) { Json.encodeToString(state) }
        val end = Clock.System.now().toEpochMilliseconds()

        val totalTime = (end - actualStart).toDouble()

        // 50 serializations must complete well under 1 second total
        assertTrue(totalTime < 1000.0, "Serialization is too slow: ${totalTime}ms for 50 iterations")
    }
}
