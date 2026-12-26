package com.kmp.base.feature.wallet.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update

/** The outbox without a database: sends through the same [deliver] as the real queue. */
class InMemoryTransferQueue(
    private val remote: WalletRemoteDataSource,
) : TransferQueue {
    private val waiting = MutableStateFlow<List<QueuedTransfer>>(emptyList())
    private val results = MutableSharedFlow<QueuedOutcome>(extraBufferCapacity = 8)
    override val queued: Flow<List<QueuedTransfer>> = waiting
    override val outcomes: SharedFlow<QueuedOutcome> = results.asSharedFlow()

    // The tests send the queue themselves ("Send now"); no timer.
    override val checkIntervalMs: Long = Long.MAX_VALUE

    /** Every delivery attempt, to show a transfer is never sent twice. */
    val attempts = mutableListOf<String>()

    override suspend fun enqueue(transfer: QueuedTransfer) = waiting.update { it + transfer }

    override suspend fun sendDue() = sendNow()

    override suspend fun sendNow() {
        for (transfer in waiting.value) {
            attempts += transfer.idempotencyKey
            val outcome = remote.deliver(transfer) ?: continue
            waiting.update { list -> list - transfer }
            results.emit(outcome)
        }
    }
}
