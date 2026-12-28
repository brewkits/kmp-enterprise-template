package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.NoConnectivityException
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.core.network.resilience.CircuitOpenException

/** How a transfer ended, from the user's point of view. */
sealed interface TransferResult {
    data class Sent(
        val transaction: Transaction,
    ) : TransferResult

    /** Refused before leaving the device: nothing was sent. */
    data object Offline : TransferResult

    data object InsufficientFunds : TransferResult

    /** The backend has paused transfers (its kill switch): nothing was sent. */
    data object Paused : TransferResult

    /** Refused for good ([code] says why): the same request can never succeed. */
    data class Rejected(
        val httpStatus: Int,
        val code: String?,
    ) : TransferResult

    /** Anything else. Retrying with the same key cannot charge twice. */
    data class Failed(
        val httpStatus: Int?,
        /** Stopped on the device by the circuit breaker, while the server is failing. */
        val neverLeft: Boolean = false,
    ) : TransferResult {
        /** Certainly not carried out: never sent, or turned away (not signed in, throttled). */
        val notProcessed: Boolean get() = neverLeft || httpStatus in NOT_PROCESSED

        private companion object {
            val NOT_PROCESSED = setOf(401, 425, 429)
        }
    }
}

/**
 * The wallet API, through the app's [NetworkClient]: bearer token, trace id, signing, GET
 * retries and the connectivity check all apply, and the showcase's chaos faults reach it.
 */
class WalletRemoteDataSource(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
    circuitBreaker: CircuitBreaker? = null,
) : BaseRemoteDataSource(networkClient, errorNormalizer, circuitBreaker = circuitBreaker) {
    suspend fun accounts(): NetworkResult<List<Account>> =
        get<WalletResponse>(WALLET).mapData { response ->
            response.accounts.map { Account(Money(it.balanceMinor, Currency(it.currency))) }
        }

    suspend fun payees(): NetworkResult<List<Payee>> {
        val result = get<List<PayeeDto>>(PAYEES)
        return result.mapData { list -> list.map { Payee(it.id, it.name, it.handle) } }
    }

    suspend fun transactions(
        cursor: String?,
        limit: Int,
    ): NetworkResult<TransactionPage> {
        val params = buildMap {
            put("limit", limit.toString())
            cursor?.let { put("cursor", it) }
        }
        return get<TransactionPageDto>(TRANSACTIONS, params).mapData { page ->
            TransactionPage(page.items.map { it.toDomain() }, page.nextCursor)
        }
    }

    /**
     * Sends money. [idempotencyKey] identifies the logical transfer, not the HTTP request: the
     * caller creates it once and passes the same key to every retry, so a transfer the server
     * already committed (its answer lost on the way back) is answered again, not repeated.
     */
    suspend fun transfer(
        payeeId: String,
        amount: Money,
        note: String?,
        idempotencyKey: String,
    ): TransferResult {
        val result = post<TransactionDto>(
            path = TRANSFERS,
            body = TransferRequest(payeeId, amount.minor, amount.currency.code, note),
            headers = mapOf(IDEMPOTENCY_HEADER to idempotencyKey),
        )
        return when (result) {
            is NetworkResult.Success -> {
                val sent = result.data ?: return TransferResult.Failed(null)
                TransferResult.Sent(sent.toDomain())
            }

            is NetworkResult.Error -> {
                result.toTransferResult()
            }
        }
    }

    // The contract is in doc/backend/WALLET_API.md.
    private fun NetworkResult.Error.toTransferResult(): TransferResult {
        val status = code
        return when {
            exception is NoConnectivityException -> TransferResult.Offline
            exception is CircuitOpenException -> TransferResult.Failed(status, neverLeft = true)
            status == LOCKED -> TransferResult.Paused
            apiError?.code == INSUFFICIENT_FUNDS -> TransferResult.InsufficientFunds
            status == null || status !in CLIENT_ERRORS || status in RETRYABLE -> TransferResult.Failed(status)
            else -> TransferResult.Rejected(status, apiError?.code)
        }
    }

    private inline fun <T, R> NetworkResult<T>.mapData(transform: (T) -> R): NetworkResult<R> =
        when (this) {
            is NetworkResult.Success -> {
                val value = data
                if (value == null) NetworkResult.Error("Empty response") else NetworkResult.Success(transform(value))
            }

            is NetworkResult.Error -> {
                this
            }
        }

    private companion object {
        const val WALLET = "/v1/wallet"
        const val PAYEES = "/v1/wallet/payees"
        const val TRANSACTIONS = "/v1/wallet/transactions"
        const val TRANSFERS = "/v1/wallet/transfers"
        const val IDEMPOTENCY_HEADER = "X-Idempotency-Key"
        const val INSUFFICIENT_FUNDS = "insufficient_funds"
        const val LOCKED = 423
        val CLIENT_ERRORS = 400..499

        /** Signed out, timed out, same key still in progress, too early, throttled. */
        val RETRYABLE = setOf(401, 408, 409, 425, 429)
    }
}
