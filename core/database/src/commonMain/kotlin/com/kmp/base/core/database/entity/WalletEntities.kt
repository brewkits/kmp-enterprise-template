package com.kmp.base.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** The last known balance of one currency account, in minor units. */
@Entity(tableName = "wallet_accounts")
data class WalletAccountEntity(
    @PrimaryKey @ColumnInfo(name = "currency") val currency: String,
    @ColumnInfo(name = "balanceMinor") val balanceMinor: Long,
)

/** A recent transaction kept for offline display; [amountMinor] is negative for money out. */
@Entity(
    tableName = "wallet_transactions",
    indices = [Index(value = ["timestampMillis"])],
)
data class WalletTransactionEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "category") val category: String,
    @ColumnInfo(name = "amountMinor") val amountMinor: Long,
    @ColumnInfo(name = "currency") val currency: String,
    @ColumnInfo(name = "timestampMillis") val timestampMillis: Long,
    @ColumnInfo(name = "note") val note: String?,
)
