package com.kmp.base.feature.portfolio.data.repository

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.network.showcase.ChaosController
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RemotePortfolioRepositoryTest {
    private object Tokens : TokenProvider {
        override suspend fun getAccessToken() = "valid_access_token"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val chaos = ChaosController()
    private val repository = RemotePortfolioRepository(
        NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = Tokens,
            authConfig = AuthConfig.commonRestPattern(),
            json = Json { ignoreUnknownKeys = true },
            engine = MockNetworkEngine.get(simulatedLatencyMs = 0L, chaos = chaos),
            connectivityChecker = { !chaos.state.value.offline },
        ),
        ConfigurableErrorNormalizer(),
        retryAfterMs = 1L,
    )

    private fun DataResult<PortfolioInfo>.info() = (this as DataResult.Success).data

    @Test
    fun theTotalIsTheCashPlusEveryHolding() =
        runTest {
            val info = repository.getPortfolio().first { it is DataResult.Success }.info()

            assertEquals(Money(1_250_050, Currency.USD), info.availableCash)
            // 12,500.50 + 10 x 184.20 + 0.5 x 64,200 + 5 x 421 + 2 x 3,450
            assertEquals(Money(5_544_750, Currency.USD), info.totalBalance)
            assertEquals(listOf("HLXR", "BTC", "QBIT", "ETH"), info.assets.map { it.symbol })
        }

    @Test
    fun aFailureIsReportedAndThePortfolioComesOnceTheServerIsBack() =
        runTest {
            chaos.setOffline(true)
            val seen = mutableListOf<DataResult<PortfolioInfo>>()
            repository
                .getPortfolio()
                .onEach {
                    seen += it
                    if (it is DataResult.Error) chaos.setOffline(false)
                }.first { it is DataResult.Success }

            assertTrue(seen.any { it is DataResult.Error })
        }

    @Test
    fun aPortfolioInYenStaysInYen() {
        val holding = HoldingDto("X", "X", quantity = 3.0, averagePriceMinor = 900, priceMinor = 1_000)
        val info = PortfolioDto("JPY", 500, 0, 0.0, listOf(holding)).toDomain()

        assertEquals(Money(3_500, Currency("JPY")), info.totalBalance)
        assertEquals(info, info.valuedAt(emptyList()))
    }
}
