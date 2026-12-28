package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/** A transfer the user confirmed while offline. Its key is the one the first attempt used. */
@Serializable
data class QueuedTransfer(
    val payeeId: String,
    val payeeName: String,
    val amountMinor: Long,
    val currency: String,
    val note: String? = null,
    val idempotencyKey: String,
    /** When the user confirmed it: the start of [VALID_FOR]. */
    val confirmedAtMillis: Long,
    /**
     * An attempt may have reached the server without its answer reaching us. Such a transfer can
     * only be settled by repeating it with the same key, never cancelled as "not sent".
     */
    val maybeSent: Boolean = false,
) {
    val amount: Money get() = Money(amountMinor, Currency(currency))

    /**
     * Too old to send: the user no longer expects this money to leave. Also when the clock says
     * it was confirmed well in the future, because its real age is then unknown.
     */
    fun expired(nowMillis: Long): Boolean {
        val age = (nowMillis - confirmedAtMillis).milliseconds
        return age > VALID_FOR || age < -CLOCK_TOLERANCE
    }

    companion object {
        /** Must stay well below how long the server remembers a key (doc/backend/WALLET_API.md). */
        val VALID_FOR: Duration = 24.hours
        private val CLOCK_TOLERANCE = 1.hours
    }
}

enum class UnsentReason {
    INSUFFICIENT_FUNDS,

    /** Refused for good: an unknown payee, a limit, a closed account... */
    REFUSED,

    /** Not confirmed by the server within [QueuedTransfer.VALID_FOR]. */
    EXPIRED,
}

/** A queued transfer that will not be tried again. Kept until the user has seen why. */
@Serializable
data class UnsentTransfer(
    val transfer: QueuedTransfer,
    val reason: UnsentReason,
)

/** Transfers waiting for the network. Each keeps its idempotency key, so it is never sent twice. */
interface TransferQueue {
    /** Oldest first. */
    val queued: Flow<List<QueuedTransfer>>

    /** Transfers that will not be sent, until [acknowledge]d; they outlive the app being closed. */
    val unsent: Flow<List<UnsentTransfer>>

    /** Each queued transfer as it goes through. */
    val delivered: SharedFlow<QueuedTransfer>

    /** How often a screen showing waiting transfers checks for ones whose backoff ran out. */
    val checkIntervalMs: Long get() = DEFAULT_CHECK_INTERVAL_MS

    /** False where there is no queue: an offline transfer then fails as before. */
    val available: Boolean get() = true

    suspend fun enqueue(transfer: QueuedTransfer)

    /** Tries every waiting transfer now, ignoring backoff: the user asked, or the network is back. */
    suspend fun sendNow()

    /** Tries only the transfers whose backoff has run out: for a periodic check. */
    suspend fun sendDue()

    /** False when it is too late: the transfer was sent, or may have been. */
    suspend fun cancel(idempotencyKey: String): Boolean

    /** The user has seen this [UnsentTransfer]. */
    suspend fun acknowledge(idempotencyKey: String)

    companion object {
        const val DEFAULT_CHECK_INTERVAL_MS = 5_000L
    }

    /** No queue: offline transfers are refused, as before this existed. */
    object Unavailable : TransferQueue {
        override val queued: Flow<List<QueuedTransfer>> = emptyFlow()
        override val unsent: Flow<List<UnsentTransfer>> = emptyFlow()
        override val delivered: SharedFlow<QueuedTransfer> = MutableSharedFlow<QueuedTransfer>().asSharedFlow()
        override val available: Boolean get() = false

        override suspend fun enqueue(transfer: QueuedTransfer) = error("no transfer queue")

        override suspend fun sendNow() = Unit

        override suspend fun sendDue() = Unit

        override suspend fun cancel(idempotencyKey: String) = false

        override suspend fun acknowledge(idempotencyKey: String) = Unit
    }
}

/** What one attempt to send a queued transfer established. */
sealed interface Delivery {
    data object Done : Delivery

    /** Certainly not carried out, and trying again can help: offline, paused, throttled. */
    data object NotSent : Delivery

    /** No usable answer: it may or may not have been carried out. */
    data object Unknown : Delivery

    /** Certainly not carried out, and trying again cannot help. */
    data class Refused(
        val reason: UnsentReason,
    ) : Delivery
}

/** Sends one queued transfer with its original key. */
suspend fun WalletRemoteDataSource.deliver(transfer: QueuedTransfer): Delivery =
    when (val result = transfer(transfer.payeeId, transfer.amount, transfer.note, transfer.idempotencyKey)) {
        is TransferResult.Sent -> Delivery.Done
        TransferResult.InsufficientFunds -> Delivery.Refused(UnsentReason.INSUFFICIENT_FUNDS)
        is TransferResult.Rejected -> Delivery.Refused(UnsentReason.REFUSED)
        TransferResult.Offline, TransferResult.Paused -> Delivery.NotSent
        is TransferResult.Failed -> if (result.notProcessed) Delivery.NotSent else Delivery.Unknown
    }
