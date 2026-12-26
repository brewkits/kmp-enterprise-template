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

    private val remote = WalletRemoteDataSource(
        NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = Tokens,
            authConfig = AuthConfig.commonRestPattern(),
            json = Json { ignoreUnknownKeys = true },
            engine = MockNetworkEngine.get(simulatedLatencyMs = 0L, chaos = chaos),
            connectivityChecker = { !chaos.state.value.offline },
        ),
        ConfigurableErrorNormalizer(),
    )

    private val queue = com.kmp.base.feature.wallet.data
        .InMemoryTransferQueue(remote)

    private fun viewModel(
        queued: Boolean = false,
        authorizer: com.kmp.base.feature.wallet.data.TransferAuthorizer =
            com.kmp.base.feature.wallet.data.TransferAuthorizer.None,
    ) = WalletViewModel(
        remote = remote,
        portfolio = Portfolio,
        cache = cache,
        newKey = { "key-${++keys}" },
        queue = if (queued) queue else com.kmp.base.feature.wallet.data.TransferQueue.Unavailable,
        authorizer = authorizer,
    )

    private suspend fun WalletViewModel.settle(check: (WalletState) -> Boolean) = state.first(check)

    /** Send, then confirm on the review step: the user's two taps. */
    private suspend fun WalletViewModel.submitAndConfirm() {
        submit()
        settle { it.send?.reviewing != null }
        confirmSend()
    }

    /** For effects outside the state (the queue's own record): polled in real time. */
    private suspend fun waitUntil(condition: () -> Boolean) =
        kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(5_000) { while (!condition()) kotlinx.coroutines.delay(10) }
        }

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
            vm.submitAndConfirm()
            val failed = vm.settle { it.send?.error != null }.send!!
            assertEquals(SendError.FAILED, failed.error)
            assertEquals(key, failed.idempotencyKey)

            chaos.setServerErrors(false)
            vm.submitAndConfirm()
            val done = vm.settle { it.lastSent != null }
            assertNull(done.send)
            assertEquals(SentReceipt("Kofi Mensah", Money(1_250), "USD"), done.lastSent)

            vm.openSend()
            val fresh = vm.settle { it.send != null }.send!!.idempotencyKey
            vm.setAmount("1")
            assertNotEquals(fresh, vm.settle { it.send?.amountText == "1" }.send?.idempotencyKey)
        }

    @Test
    fun anOfflineTransferWaitsInTheOutboxAndIsSentOnceWhenTheNetworkIsBack() =
        runTest {
            val vm = viewModel(queued = true)
            val before = vm
                .settle { !it.loading && it.accounts.isNotEmpty() }
                .accounts
                .first()
                .balance
            vm.openSend()
            vm.settle { it.send?.payees?.isNotEmpty() == true }
            vm.selectPayee("p-kofi")
            vm.setAmount("25")
            val key = vm.settle { it.send?.amountText == "25" && it.send.payeeId == "p-kofi" }.send!!.idempotencyKey

            chaos.setOffline(true)
            vm.submitAndConfirm()
            val queued = vm.settle { it.queued.isNotEmpty() && it.send == null }
            assertNull(queued.send)
            assertEquals(ReceiptStatus.QUEUED, queued.lastSent?.status)
            assertEquals(key, queued.queued.single().idempotencyKey)

            // Still offline: "Send now" keeps it waiting.
            vm.sendQueuedNow()
            waitUntil { queue.attempts.size == 1 }
            assertEquals(1, vm.state.value.queued.size)

            chaos.setOffline(false)
            vm.sendQueuedNow()
            val sent = vm.settle { it.lastSent?.status == ReceiptStatus.SENT_LATER && it.queued.isEmpty() }
            assertEquals(SentReceipt("Kofi Mensah", Money(25_00), "USD", ReceiptStatus.SENT_LATER), sent.lastSent)
            val after = vm
                .settle { !it.loading && it.accounts.first().balance != before }
                .accounts
                .first()
                .balance
            assertEquals(before - Money(25_00), after)

            // Replaying the same transfer (say its answer was lost) is answered, not repeated.
            queue.enqueue(queued.queued.single())
            vm.sendQueuedNow()
            vm.settle { it.queued.isEmpty() }
            vm.load()
            assertEquals(
                after,
                vm
                    .settle { !it.loading }
                    .accounts
                    .first()
                    .balance
            )
        }

    @Test
    fun withoutAnOutboxAnOfflineTransferIsRefusedAsBefore() =
        runTest {
            val vm = viewModel()
            vm.openSend()
            vm.selectPayee("p-mei")
            vm.setAmount("5")
            vm.settle { it.send?.amountText == "5" && it.send.payeeId == "p-mei" }
            chaos.setOffline(true)
            vm.submitAndConfirm()
            assertEquals(SendError.OFFLINE, vm.settle { it.send?.error != null }.send?.error)
        }

    @Test
    fun payeesFetchedOnceStayAvailableOffline() =
        runTest {
            val vm = viewModel(queued = true)
            vm.openSend()
            val online = vm.settle { it.send?.payees?.isNotEmpty() == true }.send!!.payees
            vm.dismissSend()

            chaos.setOffline(true)
            vm.openSend()
            val offline = vm.settle { it.send?.payeesLoading == false }.send!!
            assertEquals(false, offline.payeesFailed)
            assertEquals(online, offline.payees)
        }

    @Test
    fun nothingIsSentUntilTheReviewIsConfirmedAndTheUserProvesItIsThem() =
        runTest {
            val asked = mutableListOf<String>()
            val vm = viewModel(
                authorizer = { payee, amount, currency ->
                    asked += "$payee ${amount.format(currency)}"
                    com.kmp.base.feature.wallet.data.Authorization.APPROVED
                },
            )
            val before = vm
                .settle { !it.loading && it.accounts.isNotEmpty() }
                .accounts
                .first()
                .balance
            vm.openSend()
            vm.selectPayee("p-kofi")
            vm.setAmount("40")
            vm.settle { it.send?.amountText == "40" && it.send.payeeId == "p-kofi" }

            vm.submit()
            val review = vm.settle { it.send?.reviewing != null }.send!!
            assertEquals(Money(40_00), review.reviewing)
            vm.load()
            assertEquals(
                before,
                vm
                    .settle { !it.loading }
                    .accounts
                    .first()
                    .balance
            )
            assertEquals(emptyList(), asked)

            // "Edit" goes back with the form intact.
            vm.editTransfer()
            assertEquals("40", vm.settle { it.send?.reviewing == null }.send?.amountText)

            vm.submitAndConfirm()
            vm.settle { it.lastSent != null }
            assertEquals(listOf("Kofi Mensah " + Money(40_00).format("USD")), asked)
        }

    @Test
    fun decliningTheCheckSendsNothing() =
        runTest {
            val vm = viewModel(authorizer = { _, _, _ -> com.kmp.base.feature.wallet.data.Authorization.DECLINED })
            val before = vm
                .settle { !it.loading && it.accounts.isNotEmpty() }
                .accounts
                .first()
                .balance
            vm.openSend()
            vm.selectPayee("p-mei")
            vm.setAmount("10")
            vm.settle { it.send?.amountText == "10" && it.send.payeeId == "p-mei" }

            vm.submitAndConfirm()
            val declined = vm.settle { it.send?.error != null }.send!!
            assertEquals(SendError.NOT_AUTHORIZED, declined.error)
            assertEquals(Money(10_00), declined.reviewing)
            vm.load()
            assertEquals(
                before,
                vm
                    .settle { !it.loading }
                    .accounts
                    .first()
                    .balance
            )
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
            vm.submitAndConfirm()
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
