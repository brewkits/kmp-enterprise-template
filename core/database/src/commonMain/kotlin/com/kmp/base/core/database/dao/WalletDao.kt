package com.kmp.base.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.kmp.base.core.database.entity.WalletAccountEntity
import com.kmp.base.core.database.entity.WalletTransactionEntity

/** The wallet's offline copy: what the app last heard from the server. */
@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet_accounts ORDER BY currency")
    suspend fun accounts(): List<WalletAccountEntity>

    @Query("SELECT * FROM wallet_transactions ORDER BY timestampMillis DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<WalletTransactionEntity>

    /** Replaces the whole snapshot in one transaction, so a reader never sees half of it. */
    @Transaction
    suspend fun replaceSnapshot(
        accounts: List<WalletAccountEntity>,
        recent: List<WalletTransactionEntity>,
    ) {
        clearAccounts()
        clearTransactions()
        insertAccounts(accounts)
        insertTransactions(recent)
    }

    /** Drops everything: called on sign-out, so the next user never sees this one's money. */
    @Transaction
    suspend fun clear() {
        clearAccounts()
        clearTransactions()
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<WalletAccountEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<WalletTransactionEntity>)

    @Query("DELETE FROM wallet_accounts")
    suspend fun clearAccounts()

    @Query("DELETE FROM wallet_transactions")
    suspend fun clearTransactions()
}
