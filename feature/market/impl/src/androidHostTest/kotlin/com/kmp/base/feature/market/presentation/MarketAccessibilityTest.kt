package com.kmp.base.feature.market.presentation

import com.kmp.base.core.ui.testing.ScreenAccessibilityTest
import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import com.kmp.base.feature.market.api.repository.MarketRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test

/** Labels for screen readers and room for large text; see [ScreenAccessibilityTest]. */
class MarketAccessibilityTest(
    fontScale: Float,
) : ScreenAccessibilityTest(fontScale) {
    private val items = listOf(MarketItem("1", "HLXR", "Helix Robotics International", 15_000.25, -20.0, -1.5, 1_000L))
    private val market = mockk<MarketRepository> {
        every { connectionState } returns MutableStateFlow(WebSocketConnectionState.Connected)
        every { getMarketStream() } returns MutableStateFlow(items)
    }

    @Test
    fun theMarketPasses() {
        val viewModel = MarketViewModel(market, sampleIntervalMs = 1L)
        assertAccessible("Helix Robotics") { MarketPage(viewModel) }
    }
}
