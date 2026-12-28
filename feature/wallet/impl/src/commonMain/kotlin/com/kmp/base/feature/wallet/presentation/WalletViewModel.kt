package com.kmp.base.feature.wallet.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.common.money.parseOrNull
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.common.mvi.ExtendedMviScope
import com.kmp.base.core.common.mvi.UiAction
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.randomUUID
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.wallet.api.WalletActivityRoute
import com.kmp.base.feature.wallet.data.Account
import com.kmp.base.feature.wallet.data.Payee
import com.kmp.base.feature.wallet.data.QueuedTransfer
import com.kmp.base.feature.wallet.data.Transaction
import com.kmp.base.feature.wallet.data.Authorization
import com.kmp.base.feature.wallet.data.TransferAuthorizer
import com.kmp.base.feature.wallet.data.TransferQueue
import com.kmp.base.feature.wallet.data.TransferResult
import com.kmp.base.feature.wallet.data.UnsentTransfer
import com.kmp.base.feature.wallet.data.WalletCache
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource
import com.kmp.base.feature.wallet.data.WalletSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlin.time.Clock

enum class SendError { INVALID_AMOUNT, OFFLINE, INSUFFICIENT_FUNDS, REJECTED, FAILED, PAUSED, NOT_AUTHORIZED }

/**
 * The send sheet. [idempotencyKey] names one logical transfer: it is kept while the user
 * retries the same transfer and replaced as soon as payee, amount, currency or note change.
 */
@Immutable
data class SendState(
    val payees: List<Payee> = emptyList(),
    val payeesLoading: Boolean = true,
    val payeesFailed: Boolean = false,
    val payeeId: String? = null,
    val amountText: String = "",
    val currency: Currency = Currency.USD,
    /** The currencies the user holds an account in: money can only leave one of those. */
    val currencies: List<Currency> = listOf(currency),
    val note: String = "",
    val submitting: Boolean = false,
    val error: SendError? = null,
    val idempotencyKey: String,
    /** The amount being confirmed: set while the review step is shown, null while editing. */
    val reviewing: Money? = null,
) {
    val canSubmit: Boolean get() = payeeId != null && amountText.isNotBlank() && !submitting

    val payeeName: String get() = payees.firstOrNull { it.id == payeeId }?.name.orEmpty()
}

@Immutable
data class SentReceipt(
    val payeeName: String,
    val amount: Money,
    val status: ReceiptStatus = ReceiptStatus.SENT,
)

enum class ReceiptStatus {
    SENT,

    /** Confirmed offline: waiting in the outbox, sent once the network is back. */
    QUEUED,

    /** Sent from the outbox after the network came back. */
    SENT_LATER,

    /** Taken out of the outbox by the user before it was sent. */
    CANCELLED,
}

@Immutable
data class WalletState(
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    /** Showing the saved copy because the server could not be reached. */
    val showingSaved: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val recent: List<Transaction> = emptyList(),
    /** The portfolio's total, from :feature:portfolio:api; null until known. */
    val investments: Money? = null,
    val send: SendState? = null,
    val lastSent: SentReceipt? = null,
    /** Transfers confirmed offline, waiting in the outbox. */
    val queued: List<QueuedTransfer> = emptyList(),
    /** Transfers from the outbox that will not be sent, until the user dismisses each. */
    val unsent: List<UnsentTransfer> = emptyList(),
    /** Payees from the last successful fetch, so a transfer can be prepared offline. */
    val knownPayees: List<Payee> = emptyList(),
)

sealed interface WalletSideEffect

// One public function per user intent (load, open, edit four fields, send), as MVI asks.
@Suppress("TooManyFunctions", "LongParameterList")
@OptIn(com.kmp.base.core.common.mvi.UnsafeMviApi::class)
class WalletViewModel(
    private val remote: WalletRemoteDataSource,
    private val portfolio: PortfolioRepository,
    private val cache: WalletCache,
    private val newKey: () -> String = ::randomUUID,
    private val queue: TransferQueue = TransferQueue.Unavailable,
    private val authorizer: TransferAuthorizer = TransferAuthorizer.None,
    /** Read at the moment of sending, so a remote change needs no restart. See Feature.OFFLINE_TRANSFERS. */
    private val keepOffline: () -> Boolean = { false },
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : BaseMviViewModel<WalletState, WalletSideEffect>(initialState = WalletState()) {
    init {
        load()
        if (queue.available) watchQueue()
        launchEffect {
            // Follows the live valuation, so it matches the Portfolio tab to the cent.
            portfolio
                .getPortfolio()
                .mapNotNull { (it as? DataResult.Success)?.data?.totalBalance }
                .distinctUntilChanged()
                // A price tick is not a user intent: straight to state, outside the intent queue.
                .collect { total -> reduceState { copy(investments = total) } }
        }
    }

    fun load() =
        execute {
            reduce { copy(loading = true, loadFailed = false) }
            launchEffect(onFailure = { reduce { copy(loading = false, loadFailed = accounts.isEmpty()) } }) {
                // The saved copy first, so the screen is never empty while the network is slow.
                cache.load()?.let { saved ->
                    execute { reduce { withSaved(saved) } }
                }
                val accounts = (remote.accounts() as? NetworkResult.Success)?.data
                val firstPage = remote.transactions(cursor = null, limit = RECENT_COUNT)
                val recent = (firstPage as? NetworkResult.Success)?.data?.items
                if (accounts != null && recent != null) cache.save(WalletSnapshot(accounts, recent))
                // The server just answered: the network is back for anything still waiting.
                if (accounts != null && this@WalletViewModel
                        .state.value.queued
                        .isNotEmpty()
                ) {
                    queue.sendNow()
                }
                execute { reduce { afterRefresh(accounts, recent) } }
            }
        }

    fun openActivity() = onAction(UiAction.Navigate(WalletActivityRoute))

    fun openSend() =
        execute {
            reduce {
                val held = accounts.map { it.currency }.ifEmpty { listOf(Currency.USD) }
                val form = SendState(currency = held[0], currencies = held, idempotencyKey = newKey())
                copy(send = form, lastSent = null)
            }
            loadPayees()
        }

    fun loadPayees() =
        execute {
            reduce { copy(send = send?.copy(payeesLoading = true, payeesFailed = false)) }
            val failed: suspend WalletScope.(Exception) -> Unit = {
                reduce { copy(send = send?.copy(payeesLoading = false, payeesFailed = true)) }
            }
            launchEffect(onFailure = failed) {
                val fetched = (remote.payees() as? NetworkResult.Success)?.data
                execute {
                    reduce {
                        // Offline, the last list still lets the user prepare a transfer.
                        val payees = fetched ?: knownPayees.takeIf { it.isNotEmpty() }
                        copy(
                            knownPayees = fetched ?: knownPayees,
                            send = send?.copy(
                                payees = payees.orEmpty(),
                                payeesLoading = false,
                                payeesFailed = payees == null,
                            ),
                        )
                    }
                }
            }
        }

    fun dismissSend() = execute { reduce { copy(send = null) } }

    fun selectPayee(id: String) = editSend { copy(payeeId = id) }

    fun setAmount(text: String) = editSend { copy(amountText = text) }

    fun setCurrency(currency: Currency) = editSend { copy(currency = currency) }

    fun setNote(note: String) = editSend { copy(note = note) }

    /** Any change makes it a different transfer, so it gets a new key. */
    private fun editSend(change: SendState.() -> SendState) =
        execute {
            reduce { copy(send = send?.change()?.copy(error = null, idempotencyKey = newKey())) }
        }

    fun submit() =
        execute {
            val form = state.send ?: return@execute
            if (!form.canSubmit) return@execute
            val amount = Money.parseOrNull(form.amountText, form.currency)
            if (amount == null) {
                reduce { copy(send = form.copy(error = SendError.INVALID_AMOUNT)) }
                return@execute
            }
            // Nothing leaves yet: the user sees exactly what will be sent and confirms it.
            reduce { copy(send = form.copy(reviewing = amount, error = null)) }
        }

    /** Back from the review step to the form, keeping what was typed (and its key). */
    fun editTransfer() = execute { reduce { copy(send = send?.copy(reviewing = null, error = null)) } }

    /**
     * The confirmed transfer: a step-up check first (biometrics or the device PIN, where the
     * device has one), then the same send as before. Declining sends nothing.
     */
    fun confirmSend() =
        execute {
            val form = state.send ?: return@execute
            val amount = form.reviewing ?: return@execute
            if (form.submitting) return@execute
            reduce { copy(send = form.copy(submitting = true, error = null)) }
            launchEffect(onFailure = { finishSend(SendError.FAILED) }) {
                if (authorizer.authorize(form.payeeName, amount) == Authorization.DECLINED) {
                    execute { finishSend(SendError.NOT_AUTHORIZED) }
                    return@launchEffect
                }
                val result = remote.transfer(
                    payeeId = requireNotNull(form.payeeId),
                    amount = amount,
                    note = form.note.ifBlank { null },
                    idempotencyKey = form.idempotencyKey,
                )
                if (result == TransferResult.Offline && queue.available && keepOffline()) {
                    queue.enqueue(form.toQueued(amount, nowMillis()))
                    execute { reduce { copy(send = null, lastSent = form.receipt(amount, ReceiptStatus.QUEUED)) } }
                } else {
                    execute { if (applyTransfer(result, form, amount)) load() }
                }
            }
        }

    /** "Send now" on a waiting transfer: try the outbox at once instead of after its backoff. */
    fun sendQueuedNow() = execute { launchEffect { queue.sendNow() } }

    /** Takes a waiting transfer out of the outbox. Does nothing if it is being, or was, sent. */
    fun cancelQueued(transfer: QueuedTransfer) =
        execute {
            launchEffect {
                if (!queue.cancel(transfer.idempotencyKey)) return@launchEffect
                execute { reduce { copy(lastSent = transfer.receipt(ReceiptStatus.CANCELLED)) } }
            }
        }

    fun dismissUnsent(idempotencyKey: String) = execute { launchEffect { queue.acknowledge(idempotencyKey) } }

    /**
     * Mirrors the outbox on screen, reports each queued transfer's outcome, and while anything
     * is waiting checks every [TransferQueue.checkIntervalMs] for transfers whose backoff has run out (30 s,
     * 2 min, 5 min, ...). A successful refresh, or "Send now", sends them at once. The
     * platform's background worker drains the same outbox when the app is closed.
     */
    private fun watchQueue() {
        launchEffect { queue.queued.collect { waiting -> reduceState { copy(queued = waiting) } } }
        launchEffect { queue.unsent.collect { given -> reduceState { copy(unsent = given) } } }
        launchEffect {
            queue.delivered.collect { transfer ->
                execute { reduce { copy(lastSent = transfer.receipt(ReceiptStatus.SENT_LATER)) } }
                load()
            }
        }
        launchEffect {
            while (true) {
                delay(queue.checkIntervalMs)
                if (state.value.queued.isNotEmpty()) queue.sendDue()
            }
        }
    }

    private companion object {
        const val RECENT_COUNT = 5
    }
}

private typealias WalletScope = ExtendedMviScope<WalletState, WalletSideEffect>

/** Shows the outcome of a transfer; true when it went through (the wallet then reloads). */
private suspend fun WalletScope.applyTransfer(
    result: TransferResult,
    form: SendState,
    amount: Money,
): Boolean {
    val error = when (result) {
        is TransferResult.Sent -> null
        TransferResult.Offline -> SendError.OFFLINE
        TransferResult.InsufficientFunds -> SendError.INSUFFICIENT_FUNDS
        TransferResult.Paused -> SendError.PAUSED
        is TransferResult.Rejected -> SendError.REJECTED
        is TransferResult.Failed -> SendError.FAILED
    }
    if (error != null) {
        finishSend(error)
    } else {
        val sent = result as TransferResult.Sent
        val payee = form.payees.firstOrNull { it.id == form.payeeId }?.name ?: sent.transaction.title
        reduce { copy(send = null, lastSent = SentReceipt(payee, amount)) }
    }
    return error == null
}

// Keeps the key: tapping Send again retries the same transfer.
private suspend fun WalletScope.finishSend(error: SendError) {
    reduce { copy(send = send?.copy(submitting = false, error = error)) }
}

/** The saved copy, unless the screen already has fresher data. */
private fun WalletState.withSaved(saved: WalletSnapshot): WalletState {
    if (accounts.isNotEmpty()) return this
    return copy(accounts = saved.accounts, recent = saved.recent)
}

/** Fresh data replaces the saved copy; without it the saved copy stays, marked as such. */
private fun WalletState.afterRefresh(
    accounts: List<Account>?,
    recent: List<Transaction>?,
): WalletState {
    val fresh = accounts != null
    return copy(
        loading = false,
        accounts = accounts ?: this.accounts,
        recent = recent ?: this.recent,
        showingSaved = !fresh && this.accounts.isNotEmpty(),
        loadFailed = !fresh && this.accounts.isEmpty(),
    )
}

private fun SendState.receipt(
    amount: Money,
    status: ReceiptStatus,
) = SentReceipt(payeeName, amount, status)

/** Same key as the attempt that found no network: the server can tell it is one transfer. */
private fun SendState.toQueued(
    amount: Money,
    nowMillis: Long,
) = QueuedTransfer(
    payeeId = requireNotNull(payeeId),
    payeeName = payeeName,
    amountMinor = amount.minor,
    currency = amount.currency.code,
    note = note.ifBlank { null },
    idempotencyKey = idempotencyKey,
    confirmedAtMillis = nowMillis,
)

private fun QueuedTransfer.receipt(status: ReceiptStatus) = SentReceipt(payeeName, amount, status)
