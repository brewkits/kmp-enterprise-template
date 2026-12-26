package com.kmp.base.feature.portfolio.data.repository

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Money
import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import com.kmp.base.feature.market.api.repository.MarketRepository
import com.kmp.base.feature.portfolio.api.model.PortfolioAsset
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LivePortfolioRepositoryTest {
    private val holdings = object : PortfolioRepository {
        override fun getPortfolio(): Flow<DataResult<PortfolioInfo>> =
            flowOf(
                DataResult.Success(
                    PortfolioInfo(
                        totalBalance = Money.fromDollars(1_100.0),
                        availableCash = Money.fromDollars(100.0),
                        dailyChange = Money.ZERO,
                        dailyChangePercent = 0.0,
                        assets = persistentListOf(
                            PortfolioAsset(
                                symbol = "HLXR",
                                name = "Helix Robotics",
                                quantity = 10.0,
                                averagePrice = Money.fromDollars(90.0),
                                currentPrice = Money.fromDollars(100.0),
                            ),
                        ),
                    ),
                ),
            )
    }

    private class Market(
        prices: List<MarketItem>
    ) : MarketRepository {
        override val connectionState: StateFlow<WebSocketConnectionState> =
            MutableStateFlow(WebSocketConnectionState.Connected)
        private val feed = MutableStateFlow(prices)

        override fun getMarketStream(): Flow<List<MarketItem>> = feed
    }

    private fun quote(price: Double) = MarketItem("1", "HLXR", "Helix Robotics", price, 0.0, 0.0, 0)

    @Test
    fun holdingsAreValuedAtTheLivePriceAndCashIsAdded() =
        runTest {
            val repository = LivePortfolioRepository(holdings, Market(listOf(quote(120.0))), sampleIntervalMs = 0)

            val info = repository
                .getPortfolio()
                .filterIsInstance<DataResult.Success<PortfolioInfo>>()
                .first {
                    it.data.assets
                        .single()
                        .currentPrice == Money.fromDollars(120.0)
                }.data

            // 10 × $120 + $100 cash
            assertEquals(Money.fromDollars(1_300.0), info.totalBalance)
            assertEquals(Money.fromDollars(300.0), info.assets.single().profitLoss)
        }

    @Test
    fun twoReadersOfOneFeedGetTheSameFigure() =
        runTest {
            // The Wallet card and the Portfolio tab are two collectors of the same repository.
            val repository = LivePortfolioRepository(holdings, Market(listOf(quote(133.33))), sampleIntervalMs = 0)

            fun valued() = repository.getPortfolio().filterIsInstance<DataResult.Success<PortfolioInfo>>()

            val wallet = valued().first {
                it.data.assets
                    .single()
                    .currentPrice == Money.fromDollars(133.33)
            }
            val portfolio = valued().first {
                it.data.assets
                    .single()
                    .currentPrice == Money.fromDollars(133.33)
            }

            assertEquals(wallet.data.totalBalance, portfolio.data.totalBalance)
        }

    @Test
    fun withoutAFeedTheReferencePricesStand() =
        runTest {
            val repository = LivePortfolioRepository(holdings, Market(emptyList()), sampleIntervalMs = 0)

            val info = repository
                .getPortfolio()
                .filterIsInstance<DataResult.Success<PortfolioInfo>>()
                .first()
                .data

            assertEquals(Money.fromDollars(1_100.0), info.totalBalance)
        }
}
