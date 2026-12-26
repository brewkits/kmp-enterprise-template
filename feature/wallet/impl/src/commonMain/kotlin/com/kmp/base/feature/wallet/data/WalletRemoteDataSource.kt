package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.money.Money
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.NoConnectivityException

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

    /** Anything else. Retrying with the same key cannot charge twice. */
    data class Failed(
        val httpStatus: Int?,
    ) : TransferResult
}

/**
 * The wallet API, through the app's [NetworkClient]: bearer token, trace id, signing, GET
 * retries and the connectivity check all apply, and the showcase's chaos faults reach it.
 */
class WalletRemoteDataSource(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
) : BaseRemoteDataSource(networkClient, errorNormalizer) {
    suspend fun accounts(): NetworkResult<List<Account>> =
        get<WalletResponse>(WALLET).mapData { response ->
            response.accounts.map { Account(it.currency, Money(it.balanceMinor)) }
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
        currency: String,
        note: String?,
        idempotencyKey: String,
    ): TransferResult {
        val result = post<TransactionDto>(
            path = TRANSFERS,
            body = TransferRequest(payeeId, amount.cents, currency, note),
            headers = mapOf(IDEMPOTENCY_HEADER to idempotencyKey),
        )
        return when (result) {
            is NetworkResult.Success -> {
                val sent = result.data ?: return TransferResult.Failed(null)
                TransferResult.Sent(sent.toDomain())
            }

            is NetworkResult.Error -> {
                when {
                    result.exception is NoConnectivityException -> TransferResult.Offline
                    result.code == UNPROCESSABLE -> TransferResult.InsufficientFunds
                    result.code == LOCKED -> TransferResult.Paused
                    else -> TransferResult.Failed(result.code)
                }
            }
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
        const val UNPROCESSABLE = 422
        const val LOCKED = 423
    }
}
