package com.kmp.base.feature.wallet.presentation

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.network.showcase.ChaosController
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class WalletViewModelTest {
    private object Tokens : TokenProvider {
        override suspend fun getAccessToken() = "valid_access_token"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private object Portfolio : PortfolioRepository {
        override fun getPortfolio() =
            flowOf(
                DataResult.Success(
                    PortfolioInfo(Money(1_000_00), Money(0), Money(0), 0.0, persistentListOf()),
                ),
            )
    }

    private val chaos = ChaosController()
    private val cache = com.kmp.base.feature.wallet.data
        .InMemoryWalletCache()
    private var keys = 0

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() =
        WalletViewModel(
            remote = WalletRemoteDataSource(
                NetworkClient(
                    environment = Environment.DEMO,
                    tokenProvider = Tokens,
                    authConfig = AuthConfig.commonRestPattern(),
                    json = Json { ignoreUnknownKeys = true },
                    engine = MockNetworkEngine.get(simulatedLatencyMs = 0L, chaos = chaos),
                    connectivityChecker = { !chaos.state.value.offline },
                ),
                ConfigurableErrorNormalizer(),
            ),
            portfolio = Portfolio,
            cache = cache,
            newKey = { "key-${++keys}" },
        )

    private suspend fun WalletViewModel.settle(check: (WalletState) -> Boolean) = state.first(check)

    @Test
    fun loadsBalancesRecentActivityAndThePortfolioTotal() =
        runTest {
            val state = viewModel().settle { !it.loading && it.investments != null }

            assertEquals(listOf("USD", "EUR"), state.accounts.map { it.currency })
            assertEquals(5, state.recent.size)
            assertEquals(Money(1_000_00), state.investments)
        }

    @Test
    fun aRetryKeepsTheKeyAndAnEditReplacesIt() =
        runTest {
            val vm = viewModel()
            vm.openSend()
            vm.selectPayee("p-kofi")
            vm.setAmount("12.50")
            val key = vm.settle { it.send?.amountText == "12.50" && it.send.payeeId == "p-kofi" }.send!!.idempotencyKey

            chaos.setServerErrors(true)
            vm.submit()
            val failed = vm.settle { it.send?.error != null }.send!!
            assertEquals(SendError.FAILED, failed.error)
            assertEquals(key, failed.idempotencyKey)

            chaos.setServerErrors(false)
            vm.submit()
            val done = vm.settle { it.lastSent != null }
            assertNull(done.send)
            assertEquals(SentReceipt("Kofi Mensah", Money(1_250), "USD"), done.lastSent)

            vm.openSend()
            val fresh = vm.settle { it.send != null }.send!!.idempotencyKey
            vm.setAmount("1")
            assertNotEquals(fresh, vm.settle { it.send?.amountText == "1" }.send?.idempotencyKey)
        }

    @Test
    fun offlineAndBadAmountsAreExplained() =
        runTest {
            val vm = viewModel()
            vm.openSend()
            vm.selectPayee("p-mei")
            vm.setAmount("1.234")
            vm.settle { it.send?.amountText == "1.234" && it.send.payeeId == "p-mei" }
            vm.submit()
            assertEquals(SendError.INVALID_AMOUNT, vm.settle { it.send?.error != null }.send?.error)

            vm.setAmount("5")
            vm.settle { it.send?.amountText == "5" }
            chaos.setOffline(true)
            vm.submit()
            assertEquals(SendError.OFFLINE, vm.settle { it.send?.error != null }.send?.error)
        }

    @Test
    fun aRefreshIsSavedAndOfflineTheSavedCopyIsShown() =
        runTest {
            viewModel().settle { !it.loading && it.accounts.isNotEmpty() }
            val saved = assertNotNull(cache.snapshot)
            assertEquals(listOf("USD", "EUR"), saved.accounts.map { it.currency })

            chaos.setOffline(true)
            val offline = viewModel().settle { !it.loading && it.showingSaved }

            assertEquals(saved.accounts, offline.accounts)
            assertEquals(saved.recent, offline.recent)
            assertEquals(false, offline.loadFailed)
        }

    @Test
    fun offlineWithNothingSavedReportsTheFailure() =
        runTest {
            chaos.setOffline(true)
            val state = viewModel().settle { !it.loading }

            assertTrue(state.loadFailed)
            assertEquals(false, state.showingSaved)
        }
}
