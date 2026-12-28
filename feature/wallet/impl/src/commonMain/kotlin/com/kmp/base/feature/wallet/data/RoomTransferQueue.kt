package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.sync.OutboxTask
import com.kmp.base.core.common.sync.OutboxTaskHandler
import com.kmp.base.core.common.sync.PendingUserWork
import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.core.database.DatabaseManager
import com.kmp.base.core.database.RoomOutboxDataSource
import com.kmp.base.core.database.dao.OutboxDao
import com.kmp.base.core.database.entity.OutboxEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlin.time.Clock

/**
 * The queue, in the encrypted database's outbox: transfers survive the app being killed, are sent
 * by the same SyncWorker as every other outbox task (here, or by the platform's background
 * worker), and are dropped on sign-out with the rest of the outbox.
 *
 * It is also the outbox handler for its tasks, so it decides what each answer means. The worker
 * is resolved on use: SyncWorker is built from every handler, this one included.
 */
// The queue, the outbox handler and the sign-out check are three small views of the same rows.
@Suppress("TooManyFunctions")
class RoomTransferQueue(
    private val outbox: suspend () -> OutboxDao,
    private val remote: WalletRemoteDataSource,
    private val syncWorker: () -> SyncWorker,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    override val checkIntervalMs: Long = TransferQueue.DEFAULT_CHECK_INTERVAL_MS,
) : TransferQueue,
    OutboxTaskHandler,
    PendingUserWork {
    constructor(
        databaseManager: DatabaseManager,
        remote: WalletRemoteDataSource,
        syncWorker: () -> SyncWorker,
    ) : this({ databaseManager.getDatabase().outboxDao() }, remote, syncWorker)

    private val sent = MutableSharedFlow<QueuedTransfer>(extraBufferCapacity = DELIVERED_BUFFER)
    override val delivered: SharedFlow<QueuedTransfer> = sent.asSharedFlow()

    override val queued: Flow<List<QueuedTransfer>> = observe(TYPE, ::transferIn)
    override val unsent: Flow<List<UnsentTransfer>> = observe(UNSENT_TYPE, ::unsentIn)

    private fun <T : Any> observe(
        type: String,
        decode: (String) -> T?,
    ): Flow<List<T>> =
        flow {
            val rows = outbox().observeByType(type)
            emitAll(rows.map { list -> list.mapNotNull { decode(it.payload) } })
        }

    override suspend fun enqueue(transfer: QueuedTransfer) {
        val row = OutboxEntity(type = TYPE, payload = json.encodeToString(transfer), createdAt = nowMillis())
        outbox().insertTask(row)
    }

    override suspend fun sendNow() {
        // A fresh retry budget too. Being offline uses the budget up, so without this a transfer
        // could stay parked although the network is back; expiry is what bounds the retries.
        outbox().makeDue(TYPE)
        sendDue()
    }

    override suspend fun sendDue() {
        val dao = outbox()
        // The worker skips parked tasks, so it would never notice that one has expired.
        syncWorker().whileIdle {
            for (row in dao.getByType(TYPE)) {
                val transfer = transferIn(row.payload) ?: continue
                if (transfer.expired(nowMillis())) giveUp(dao, row.id, transfer, UnsentReason.EXPIRED)
            }
        }
        syncWorker().performFullSync(RoomOutboxDataSource(dao))
    }

    override suspend fun cancel(idempotencyKey: String): Boolean {
        val dao = outbox()
        // Not while the worker is sending: "cancelled" must never be said of money that left.
        return syncWorker().whileIdle {
            val row = dao.getByType(TYPE).firstOrNull { transferIn(it.payload)?.idempotencyKey == idempotencyKey }
            val cancellable = row != null && transferIn(row.payload)?.maybeSent == false
            cancellable && dao.deleteById(row.id) > 0
        }
    }

    override suspend fun acknowledge(idempotencyKey: String) {
        val dao = outbox()
        dao
            .getByType(UNSENT_TYPE)
            .filter { unsentIn(it.payload)?.transfer?.idempotencyKey == idempotencyKey }
            .forEach { dao.deleteById(it.id) }
    }

    override suspend fun count(): Int = outbox().getByType(TYPE).size

    override fun canHandle(task: OutboxTask): Boolean = task.type == TYPE

    /** True when the task is settled (sent, given up, or unreadable); false keeps it for a retry. */
    override suspend fun handle(task: OutboxTask): Boolean {
        val dao = outbox()
        val transfer = transferIn(task.payload)
        return when {
            // Can never succeed: dropped rather than retried forever.
            transfer == null -> true

            transfer.expired(nowMillis()) -> giveUp(dao, task.id, transfer, UnsentReason.EXPIRED)

            else -> send(dao, task.id, transfer)
        }
    }

    private suspend fun send(
        dao: OutboxDao,
        id: Long,
        transfer: QueuedTransfer,
    ): Boolean {
        // Known not to leave the device: nothing to mark, so it stays cancellable all the while.
        if (!remote.networkClient.isOnline()) return false
        // Before sending, not after: if the app dies in between, nobody knows whether it arrived.
        dao.updatePayload(id, json.encodeToString(transfer.copy(maybeSent = true)))
        return when (val delivery = remote.deliver(transfer)) {
            Delivery.Done -> {
                sent.emit(transfer)
                true
            }

            is Delivery.Refused -> {
                giveUp(dao, id, transfer, delivery.reason)
            }

            Delivery.NotSent -> {
                // Back to what was known before this attempt.
                dao.updatePayload(id, json.encodeToString(transfer))
                false
            }

            Delivery.Unknown -> {
                false
            }
        }
    }

    private suspend fun giveUp(
        dao: OutboxDao,
        id: Long,
        transfer: QueuedTransfer,
        reason: UnsentReason,
    ): Boolean {
        val notice = OutboxEntity(
            type = UNSENT_TYPE,
            payload = json.encodeToString(UnsentTransfer(transfer, reason)),
            createdAt = nowMillis(),
            // A message for the user, not work: never due.
            nextRetryAt = Long.MAX_VALUE,
        )
        dao.replaceTask(id, notice)
        return true
    }

    private fun transferIn(payload: String) = decode<QueuedTransfer>(payload)

    private fun unsentIn(payload: String) = decode<UnsentTransfer>(payload)

    private inline fun <reified T> decode(payload: String): T? {
        val decoded = runCatching { json.decodeFromString<T>(payload) }
        return decoded.getOrNull()
    }

    companion object {
        const val TYPE = "wallet.transfer"
        const val UNSENT_TYPE = "wallet.transfer.unsent"
        private const val DELIVERED_BUFFER = 8
    }
}
