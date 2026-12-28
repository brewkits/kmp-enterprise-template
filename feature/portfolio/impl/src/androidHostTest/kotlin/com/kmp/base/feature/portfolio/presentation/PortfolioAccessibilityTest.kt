package com.kmp.base.feature.portfolio.presentation

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.ui.testing.ScreenAccessibilityTest
import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import com.kmp.base.feature.market.api.repository.MarketRepository
import com.kmp.base.feature.portfolio.api.model.PortfolioAsset
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.user.api.User
import com.kmp.base.feature.user.api.UserRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Test

/** Labels for screen readers and room for large text; see [ScreenAccessibilityTest]. */
class PortfolioAccessibilityTest(
    fontScale: Float,
) : ScreenAccessibilityTest(fontScale) {
    private fun usd(amount: Double) = Money.ofMajor(amount, Currency.USD)

    private val info = PortfolioInfo(
        totalBalance = usd(1_234_567.89),
        availableCash = usd(200.0),
        dailyChange = usd(-10.0),
        dailyChangePercent = -1.0,
        assets = persistentListOf(
            PortfolioAsset("HLXR", "Helix Robotics International", 10.0, usd(150.0), usd(15_000.0)),
        ),
    )
    private val portfolio = mockk<PortfolioRepository> {
        every { getPortfolio() } returns flowOf(DataResult.Success(info))
    }
    private val market = mockk<MarketRepository> {
        every { connectionState } returns MutableStateFlow(WebSocketConnectionState.Connected)
        every { getMarketStream() } returns flowOf(emptyList())
    }
    private val user = mockk<UserRepository> {
        every { getUserFlow() } returns flowOf(User("1", "test@example.com", "Test User", null, null))
    }

    @Test
    fun thePortfolioPasses() {
        val viewModel = PortfolioViewModel(portfolio, market, user, sampleIntervalMs = 0L)
        assertAccessible("Helix Robotics") { PortfolioPage(viewModel) }
    }
}
