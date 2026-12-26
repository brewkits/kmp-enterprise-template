package com.kmp.base.feature.wallet.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.model.DataResult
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
import com.kmp.base.feature.wallet.data.Transaction
import com.kmp.base.feature.wallet.data.TransferResult
import com.kmp.base.feature.wallet.data.WalletCache
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource
import com.kmp.base.feature.wallet.data.WalletSnapshot
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull

enum class SendError { INVALID_AMOUNT, OFFLINE, INSUFFICIENT_FUNDS, FAILED }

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
    val currency: String = "USD",
    val note: String = "",
    val submitting: Boolean = false,
    val error: SendError? = null,
    val idempotencyKey: String,
) {
    val canSubmit: Boolean get() = payeeId != null && amountText.isNotBlank() && !submitting
}

@Immutable
data class SentReceipt(
    val payeeName: String,
    val amount: Money,
    val currency: String,
)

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
)

sealed interface WalletSideEffect

// One public function per user intent (load, open, edit four fields, send), as MVI asks.
@Suppress("TooManyFunctions")
@OptIn(com.kmp.base.core.common.mvi.UnsafeMviApi::class)
class WalletViewModel(
    private val remote: WalletRemoteDataSource,
    private val portfolio: PortfolioRepository,
    private val cache: WalletCache,
    private val newKey: () -> String = ::randomUUID,
) : BaseMviViewModel<WalletState, WalletSideEffect>(initialState = WalletState()) {
    init {
        load()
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
                execute { reduce { afterRefresh(accounts, recent) } }
            }
        }

    fun openActivity() = onAction(UiAction.Navigate(WalletActivityRoute))

    fun openSend() =
        execute {
            reduce { copy(send = SendState(idempotencyKey = newKey()), lastSent = null) }
            loadPayees()
        }

    fun loadPayees() =
        execute {
            reduce { copy(send = send?.copy(payeesLoading = true, payeesFailed = false)) }
            val failed: suspend WalletScope.(Exception) -> Unit = {
                reduce { copy(send = send?.copy(payeesLoading = false, payeesFailed = true)) }
            }
            launchEffect(onFailure = failed) {
                val payees = (remote.payees() as? NetworkResult.Success)?.data
                execute {
                    reduce {
                        copy(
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

    fun setCurrency(currency: String) = editSend { copy(currency = currency) }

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
            val amount = Money.parseOrNull(form.amountText)
            if (amount == null) {
                reduce { copy(send = form.copy(error = SendError.INVALID_AMOUNT)) }
                return@execute
            }
            reduce { copy(send = form.copy(submitting = true, error = null)) }
            launchEffect(onFailure = { finishSend(SendError.FAILED) }) {
                val result = remote.transfer(
                    payeeId = requireNotNull(form.payeeId),
                    amount = amount,
                    currency = form.currency,
                    note = form.note.ifBlank { null },
                    idempotencyKey = form.idempotencyKey,
                )
                execute { if (applyTransfer(result, form, amount)) load() }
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
        is TransferResult.Failed -> SendError.FAILED
    }
    if (error != null) {
        finishSend(error)
    } else {
        val sent = result as TransferResult.Sent
        val payee = form.payees.firstOrNull { it.id == form.payeeId }?.name ?: sent.transaction.title
        reduce { copy(send = null, lastSent = SentReceipt(payee, amount, form.currency)) }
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
