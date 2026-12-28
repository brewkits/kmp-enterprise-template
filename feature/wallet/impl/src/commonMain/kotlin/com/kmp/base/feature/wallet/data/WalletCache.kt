package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.database.DatabaseManager
import com.kmp.base.core.database.entity.WalletAccountEntity
import com.kmp.base.core.database.entity.WalletTransactionEntity
import kotlin.time.Instant

/** What the wallet showed last time it reached the server. */
data class WalletSnapshot(
    val accounts: List<Account>,
    val recent: List<Transaction>,
)

/** The wallet's offline copy. */
interface WalletCache {
    /** Null when nothing has been saved yet (first launch, or after sign-out). */
    suspend fun load(): WalletSnapshot?

    suspend fun save(snapshot: WalletSnapshot)
}

/** [WalletCache] in the app's encrypted Room database (SQLCipher). */
class RoomWalletCache(
    private val databaseManager: DatabaseManager,
    private val recentLimit: Int = RECENT_LIMIT,
) : WalletCache {
    override suspend fun load(): WalletSnapshot? {
        val dao = databaseManager.getDatabase().walletDao()
        val accounts = dao.accounts()
        if (accounts.isEmpty()) return null
        return WalletSnapshot(
            accounts = accounts.map { Account(Money(it.balanceMinor, Currency(it.currency))) },
            recent = dao.recent(recentLimit).map { it.toDomain() },
        )
    }

    override suspend fun save(snapshot: WalletSnapshot) {
        databaseManager.getDatabase().walletDao().replaceSnapshot(
            accounts = snapshot.accounts.map { WalletAccountEntity(it.currency.code, it.balance.minor) },
            recent = snapshot.recent.map { it.toEntity() },
        )
    }

    private companion object {
        const val RECENT_LIMIT = 20
    }
}

private fun WalletTransactionEntity.toDomain() =
    Transaction(
        id = id,
        title = title,
        category = category,
        amount = Money(amountMinor, Currency(currency)),
        time = Instant.fromEpochMilliseconds(timestampMillis),
        note = note,
    )

private fun Transaction.toEntity() =
    WalletTransactionEntity(
        id = id,
        title = title,
        category = category,
        amountMinor = amount.minor,
        currency = amount.currency.code,
        timestampMillis = time.toEpochMilliseconds(),
        note = note,
    )
