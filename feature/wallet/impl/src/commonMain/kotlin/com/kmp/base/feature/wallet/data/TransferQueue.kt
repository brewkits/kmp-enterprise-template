package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.money.Money
import com.kmp.base.core.common.sync.OutboxTask
import com.kmp.base.core.common.sync.OutboxTaskHandler
import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.core.database.DatabaseManager
import com.kmp.base.core.database.RoomOutboxDataSource
import com.kmp.base.core.database.entity.OutboxEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Clock

/** A transfer the user confirmed while offline. Its key is the one the first attempt used. */
@Serializable
data class QueuedTransfer(
    val payeeId: String,
    val payeeName: String,
    val amountMinor: Long,
    val currency: String,
    val note: String? = null,
    val idempotencyKey: String,
) {
    val amount: Money get() = Money(amountMinor)
}

/** What became of a queued transfer once it could be sent. */
sealed interface QueuedOutcome {
    val transfer: QueuedTransfer

    data class Delivered(
        override val transfer: QueuedTransfer
    ) : QueuedOutcome

    /** The server refused it (insufficient funds): it is not tried again. */
    data class Declined(
        override val transfer: QueuedTransfer
    ) : QueuedOutcome
}

/**
 * Transfers waiting for the network. They live in the encrypted database's outbox, so they
 * survive the app being killed, are sent by the same SyncWorker as every other outbox task
 * (here, or by the platform's background worker), and are dropped on sign-out with the rest
 * of the outbox. Each keeps its idempotency key: a transfer the server already committed is
 * answered again, never repeated.
 */
interface TransferQueue {
    val queued: Flow<List<QueuedTransfer>>
    val outcomes: SharedFlow<QueuedOutcome>

    /** How often a screen showing waiting transfers checks for ones whose backoff ran out. */
    val checkIntervalMs: Long get() = DEFAULT_CHECK_INTERVAL_MS

    /** False where there is no queue: an offline transfer then fails as before. */
    val available: Boolean get() = true

    suspend fun enqueue(transfer: QueuedTransfer)

    /** Tries every waiting transfer now, ignoring backoff: the user asked, or the network is back. */
    suspend fun sendNow()

    /** Tries only the transfers whose backoff has run out: for a periodic check. */
    suspend fun sendDue()

    companion object {
        const val DEFAULT_CHECK_INTERVAL_MS = 5_000L
    }

    /** No queue: offline transfers are refused, as before this existed. */
    object Unavailable : TransferQueue {
        override val queued: Flow<List<QueuedTransfer>> = emptyFlow()
        override val outcomes: SharedFlow<QueuedOutcome> = MutableSharedFlow<QueuedOutcome>().asSharedFlow()
        override val available: Boolean get() = false

        override suspend fun enqueue(transfer: QueuedTransfer) = error("no transfer queue")

        override suspend fun sendNow() = Unit

        override suspend fun sendDue() = Unit
    }
}

/**
 * The outbox-backed queue. It is also the outbox handler for its tasks, so it can report each
 * outcome. [syncWorker] is resolved on use: SyncWorker is built from every handler, this one
 * included.
 */
class RoomTransferQueue(
    private val databaseManager: DatabaseManager,
    private val remote: WalletRemoteDataSource,
    private val syncWorker: () -> SyncWorker,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : TransferQueue,
    OutboxTaskHandler {
    private val results = MutableSharedFlow<QueuedOutcome>(extraBufferCapacity = OUTCOME_BUFFER)
    override val outcomes: SharedFlow<QueuedOutcome> = results.asSharedFlow()

    override val queued: Flow<List<QueuedTransfer>> =
        flow {
            val dao = databaseManager.getDatabase().outboxDao()
            emitAll(dao.observeByType(TYPE).map { rows -> rows.mapNotNull { decode(it.payload) } })
        }

    override suspend fun enqueue(transfer: QueuedTransfer) {
        databaseManager.getDatabase().outboxDao().insertTask(
            OutboxEntity(
                type = TYPE,
                payload = json.encodeToString(QueuedTransfer.serializer(), transfer),
                createdAt = Clock.System.now().toEpochMilliseconds(),
            ),
        )
    }

    override suspend fun sendNow() {
        val dao = databaseManager.getDatabase().outboxDao()
        dao.makeDue(TYPE)
        syncWorker().performFullSync(RoomOutboxDataSource(dao))
    }

    override suspend fun sendDue() {
        syncWorker().performFullSync(RoomOutboxDataSource(databaseManager.getDatabase().outboxDao()))
    }

    override fun canHandle(task: OutboxTask): Boolean = task.type == TYPE

    /** True removes the task (sent, refused, or unreadable); false keeps it for a retry. */
    override suspend fun handle(task: OutboxTask): Boolean {
        // An unreadable payload can never succeed: dropped rather than retried forever.
        val transfer = decode(task.payload)
        val outcome = transfer?.let { remote.deliver(it) }
        outcome?.let { results.emit(it) }
        return transfer == null || outcome != null
    }

    private fun decode(payload: String): QueuedTransfer? {
        val serializer = QueuedTransfer.serializer()
        return runCatching { json.decodeFromString(serializer, payload) }.getOrNull()
    }

    companion object {
        const val TYPE = "wallet.transfer"
        private const val OUTCOME_BUFFER = 8
    }
}

/**
 * Sends one queued transfer with its original key. Null while it cannot be sent yet (still
 * offline, or the server failed): the caller keeps it and tries again later.
 */
suspend fun WalletRemoteDataSource.deliver(transfer: QueuedTransfer): QueuedOutcome? =
    when (
        transfer(
            payeeId = transfer.payeeId,
            amount = transfer.amount,
            currency = transfer.currency,
            note = transfer.note,
            idempotencyKey = transfer.idempotencyKey,
        )
    ) {
        is TransferResult.Sent -> QueuedOutcome.Delivered(transfer)
        TransferResult.InsufficientFunds -> QueuedOutcome.Declined(transfer)
        TransferResult.Offline, is TransferResult.Failed -> null
    }
