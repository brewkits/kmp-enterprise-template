package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.money.Money
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** One currency account. [balance] is in that currency's minor units (cents). */
data class Account(
    val currency: String,
    val balance: Money,
)

data class Payee(
    val id: String,
    val name: String,
    val handle: String,
)

/** A money movement; [amount] is negative for money going out. */
data class Transaction(
    val id: String,
    val title: String,
    val category: String,
    val amount: Money,
    val currency: String,
    val time: Instant,
    val note: String? = null,
)

data class TransactionPage(
    val items: List<Transaction>,
    val nextCursor: String?,
)

// ── Wire format (see DemoWalletServer for the contract) ─────────────────────────────────────

@Serializable
internal data class WalletResponse(
    val accounts: List<AccountDto>,
)

@Serializable
internal data class AccountDto(
    val currency: String,
    val balanceMinor: Long,
)

@Serializable
internal data class PayeeDto(
    val id: String,
    val name: String,
    val handle: String,
)

@Serializable
internal data class TransactionDto(
    val id: String,
    val title: String,
    val category: String,
    val amountMinor: Long,
    val currency: String,
    val timestampMillis: Long,
    val note: String? = null,
)

@Serializable
internal data class TransactionPageDto(
    val items: List<TransactionDto>,
    val nextCursor: String? = null,
)

@Serializable
internal data class TransferRequest(
    val payeeId: String,
    val amountMinor: Long,
    val currency: String,
    val note: String? = null,
)

internal fun TransactionDto.toDomain() =
    Transaction(
        id = id,
        title = title,
        category = category,
        amount = Money(amountMinor),
        currency = currency,
        time = Instant.fromEpochMilliseconds(timestampMillis),
        note = note,
    )
