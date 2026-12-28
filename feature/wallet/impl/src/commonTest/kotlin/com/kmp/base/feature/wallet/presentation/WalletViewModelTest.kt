package com.kmp.base.feature.wallet.presentation

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.network.showcase.ChaosController
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.wallet.data.InMemoryOutboxDao
import com.kmp.base.feature.wallet.data.RoomTransferQueue
import com.kmp.base.feature.wallet.data.UnsentReason
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource
import kotlinx.collections.immutable.persistentListOf
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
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
                    PortfolioInfo(usd(1_000_00), usd(0), usd(0), 0.0, persistentListOf()),
                ),
            )
    }

    private val chaos = ChaosController()
    private val cache = com.kmp.base.feature.wallet.data
        .InMemoryWalletCache()
    private var keys = 0

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    private val opened = mutableListOf<WalletViewModel>()

    // Their work runs on real threads. Left running, it would reach Dispatchers.Main after the
    // reset and fail whichever test happens to come next.
    @AfterTest
    fun tearDown() {
        runTest {
            opened.forEach {
                it.viewModelScope.coroutineContext.job
                    .cancelAndJoin()
            }
        }
        Dispatchers.resetMain()
    }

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

    private val outbox = InMemoryOutboxDao()

    // The tests send the queue themselves ("Send now"); no timer.
    private val queue: RoomTransferQueue =
        RoomTransferQueue({ outbox }, remote, { worker }, checkIntervalMs = Long.MAX_VALUE)
    private val worker: SyncWorker by lazy { SyncWorker(listOf(queue)) }

    private var keepOffline = true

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
        keepOffline = { keepOffline },
    ).also { opened += it }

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

            assertEquals(listOf(Currency.USD, Currency.EUR), state.accounts.map { it.currency })
            assertEquals(5, state.recent.size)
            assertEquals(usd(1_000_00), state.investments)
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
            assertEquals(SentReceipt("Kofi Mensah", usd(1_250)), done.lastSent)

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
            waitUntil {
                outbox.rows.value
                    .single()
                    .retryCount == 1
            }
            assertEquals(1, vm.state.value.queued.size)

            chaos.setOffline(false)
            vm.sendQueuedNow()
            val sent = vm.settle { it.lastSent?.status == ReceiptStatus.SENT_LATER && it.queued.isEmpty() }
            assertEquals(SentReceipt("Kofi Mensah", usd(25_00), ReceiptStatus.SENT_LATER), sent.lastSent)
            val after = vm
                .settle { !it.loading && it.accounts.first().balance != before }
                .accounts
                .first()
                .balance
            assertEquals(before - usd(25_00), after)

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

    private suspend fun WalletViewModel.queueOffline(amount: String) {
        openSend()
        settle { it.send?.payees?.isNotEmpty() == true }
        selectPayee("p-kofi")
        setAmount(amount)
        settle { it.send?.amountText == amount && it.send.payeeId == "p-kofi" }
        chaos.setOffline(true)
        submitAndConfirm()
        settle { it.queued.isNotEmpty() && it.send == null }
    }

    @Test
    fun aWaitingTransferCanBeCancelledAndIsNeverSent() =
        runTest {
            val vm = viewModel(queued = true)
            vm.queueOffline("25")
            vm.cancelQueued(
                vm.state.value.queued
                    .single()
            )
            val cancelled = vm.settle { it.queued.isEmpty() && it.lastSent?.status == ReceiptStatus.CANCELLED }
            assertEquals(usd(25_00), cancelled.lastSent?.amount)
        }

    @Test
    fun switchedOffAnOfflineTransferIsRefusedAndNothingIsKept() =
        runTest {
            keepOffline = false
            val vm = viewModel(queued = true)
            vm.openSend()
            vm.selectPayee("p-mei")
            vm.setAmount("5")
            vm.settle { it.send?.amountText == "5" && it.send.payeeId == "p-mei" }
            chaos.setOffline(true)
            vm.submitAndConfirm()
            assertEquals(SendError.OFFLINE, vm.settle { it.send?.error != null }.send?.error)
            assertTrue(queue.queued.first().isEmpty())

            // Switched on remotely: the same screen now keeps it.
            keepOffline = true
            vm.confirmSend()
            assertEquals(1, vm.settle { it.queued.isNotEmpty() && it.send == null }.queued.size)
        }

    @Test
    fun switchingOffStillShowsAndSendsWhatIsAlreadyWaiting() =
        runTest {
            viewModel(queued = true).queueOffline("5")
            keepOffline = false
            val vm = viewModel(queued = true)
            vm.settle { it.queued.size == 1 }
            chaos.setOffline(false)
            vm.sendQueuedNow()
            vm.settle { it.queued.isEmpty() && it.lastSent?.status == ReceiptStatus.SENT_LATER }
        }

    @Test
    fun aQueuedTransferTheAccountCannotCoverIsExplainedUntilDismissed() =
        runTest {
            val vm = viewModel(queued = true)
            vm.queueOffline("99999999")
            chaos.setOffline(false)
            vm.sendQueuedNow()
            val unsent = vm.settle { it.unsent.isNotEmpty() && it.queued.isEmpty() }.unsent.single()
            assertEquals(UnsentReason.INSUFFICIENT_FUNDS, unsent.reason)

            vm.dismissUnsent(unsent.transfer.idempotencyKey)
            vm.settle { it.unsent.isEmpty() }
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
                authorizer = { payee, amount ->
                    asked += "$payee ${amount.format()}"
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
            assertEquals(usd(40_00), review.reviewing)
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
            assertEquals(listOf("Kofi Mensah " + usd(40_00).format()), asked)
        }

    @Test
    fun decliningTheCheckSendsNothing() =
        runTest {
            val vm = viewModel(authorizer = { _, _ -> com.kmp.base.feature.wallet.data.Authorization.DECLINED })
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
            assertEquals(usd(10_00), declined.reviewing)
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
            assertEquals(listOf(Currency.USD, Currency.EUR), saved.accounts.map { it.currency })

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

private fun usd(minor: Long) = Money(minor, Currency.USD)
