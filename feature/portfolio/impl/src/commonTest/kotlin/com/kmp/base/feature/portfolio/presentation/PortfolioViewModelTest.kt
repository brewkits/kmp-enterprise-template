package com.kmp.base.feature.portfolio.presentation

import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.repository.MarketRepository
import com.kmp.base.feature.portfolio.api.model.PortfolioAsset
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.user.api.User
import com.kmp.base.feature.user.api.UserRepository
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

@OptIn(ExperimentalCoroutinesApi::class)
internal class PortfolioViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakePortfolioRepository : PortfolioRepository {
        val mockInfo = PortfolioInfo(
            totalBalance = Money.ofMajor(1000.0, Currency.USD),
            availableCash = Money.ofMajor(200.0, Currency.USD),
            dailyChange = Money.ofMajor(10.0, Currency.USD),
            dailyChangePercent = 1.0,
            assets = persistentListOf(
                // Value = $1500
                PortfolioAsset(
                    "HLXR",
                    "Helix Robotics",
                    10.0,
                    Money.ofMajor(150.0, Currency.USD),
                    Money.ofMajor(150.0, Currency.USD),
                ),
            )
        )

        override fun getPortfolio(): Flow<DataResult<PortfolioInfo>> = flowOf(DataResult.Success(mockInfo))
    }

    private open class FakeUserRepository : UserRepository {
        val mockUser = User("1", "test@example.com", "Test User", null, null)

        override suspend fun getProfile(id: String): Flow<DataResult<User>> = flowOf(DataResult.Success(mockUser))

        override fun getUserFlow(): Flow<User?> = flowOf(mockUser)

        override suspend fun clearUserData() = Unit
    }

    private class FakeMarketRepository : MarketRepository {
        private val _flow = MutableSharedFlow<List<MarketItem>>(replay = 1)
        override val connectionState: StateFlow<WebSocketConnectionState> =
            MutableStateFlow(WebSocketConnectionState.Connected)

        override fun getMarketStream(): Flow<List<MarketItem>> = _flow

        fun emit(items: List<MarketItem>) {
            _flow.tryEmit(items)
        }
    }

    private lateinit var portfolioRepository: FakePortfolioRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var marketRepository: FakeMarketRepository
    private lateinit var viewModel: PortfolioViewModel

    @BeforeTest
    internal fun setup() {
        Dispatchers.setMain(testDispatcher)
        portfolioRepository = FakePortfolioRepository()
        userRepository = FakeUserRepository()
        marketRepository = FakeMarketRepository()

        // Emit initial market data
        marketRepository.emit(emptyList())

        viewModel = PortfolioViewModel(
            portfolioRepository = portfolioRepository,
            marketRepository = marketRepository,
            userRepository = userRepository,
            backgroundDispatcher = testDispatcher,
            sampleIntervalMs = 0L // Disable sampling in tests
        )
    }

    @AfterTest
    internal fun tearDown() {
        viewModel.clear()
        Dispatchers.resetMain()
    }

    @Test
    internal fun `loads portfolio and user data`() =
        runTest {
            val state = viewModel.state.value
            assertFalse(state.isLoading)
            assertNotNull(state.portfolio)
            assertEquals("Test User", state.username)
        }

    @Test
    internal fun `portfolio updates total balance when market price changes`() =
        runTest {
            // Initial HLXR price 150, 10 shares -> 1500 value + 200 cash = 1700
            // (Wait, FakePortfolioRepository.mockInfo has totalBalance=1000 but assets value=1500,
            //  it's a fake so let's just observe the change)

            // Emit new price for HLXR
            marketRepository.emit(
                listOf(
                    MarketItem("1", "HLXR", "Helix Robotics", 200.0, 0.0, 0.0, 100L)
                )
            )

            val state = viewModel.state.value
            val hlxr = state.portfolio?.assets?.find { it.symbol == "HLXR" }
            assertEquals(Money.ofMajor(200.0, Currency.USD), hlxr?.currentPrice)
            assertEquals(Money.ofMajor(2000.0, Currency.USD), hlxr?.totalValue)
            // newBalance = $2000 (assets) + $200 (cash) = $2200
            assertEquals(Money.ofMajor(2200.0, Currency.USD), state.portfolio?.totalBalance)
            viewModel.clear()
        }

    @Test
    internal fun `shows portfolio even if user data is missing`() =
        runTest {
            val userRepositoryWithNoUser = object : FakeUserRepository() {
                override fun getUserFlow(): Flow<User?> = flowOf(null)
            }

            val viewModelWithNoUser = PortfolioViewModel(
                portfolioRepository,
                marketRepository,
                userRepositoryWithNoUser,
                testDispatcher,
                sampleIntervalMs = 0L
            )

            val state = viewModelWithNoUser.state.value
            assertFalse(state.isLoading)
            assertEquals("Guest", state.username)
            viewModelWithNoUser.clear()
        }
}
