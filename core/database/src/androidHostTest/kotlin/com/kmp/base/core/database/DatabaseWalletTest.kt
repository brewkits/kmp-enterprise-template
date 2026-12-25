package com.kmp.base.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kmp.base.core.database.dao.WalletDao
import com.kmp.base.core.database.entity.WalletAccountEntity
import com.kmp.base.core.database.entity.WalletTransactionEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class DatabaseWalletTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: WalletDao

    @Before
    fun setup() {
        db = Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.walletDao()
    }

    @After
    fun tearDown() = db.close()

    private fun tx(
        id: String,
        at: Long,
    ) = WalletTransactionEntity(id, "Orchard Foods", "GROCERIES", -1_000, "USD", at, null)

    @Test
    fun aSnapshotReplacesThePreviousOneEntirely() =
        runTest {
            val accounts = listOf(WalletAccountEntity("USD", 100), WalletAccountEntity("EUR", 50))
            dao.replaceSnapshot(accounts, listOf(tx("a", 1)))
            dao.replaceSnapshot(listOf(WalletAccountEntity("USD", 70)), listOf(tx("b", 2), tx("c", 3)))

            assertEquals(listOf(WalletAccountEntity("USD", 70)), dao.accounts())
            assertEquals(listOf("c", "b"), dao.recent(10).map { it.id })
        }

    @Test
    fun recentIsNewestFirstAndLimited() =
        runTest {
            dao.replaceSnapshot(emptyList(), (1..8).map { tx("t$it", it.toLong()) })

            assertEquals(listOf("t8", "t7", "t6"), dao.recent(3).map { it.id })
        }

    @Test
    fun clearForgetsEverything() =
        runTest {
            dao.replaceSnapshot(listOf(WalletAccountEntity("USD", 100)), listOf(tx("a", 1)))
            dao.clear()

            assertTrue(dao.accounts().isEmpty())
            assertTrue(dao.recent(10).isEmpty())
        }
}
