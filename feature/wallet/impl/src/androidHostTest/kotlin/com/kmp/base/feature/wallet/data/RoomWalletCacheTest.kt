package com.kmp.base.feature.wallet.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.common.security.EncryptionKeyProvider
import com.kmp.base.core.database.AppDatabase
import com.kmp.base.core.database.DatabaseManager
import com.kmp.base.core.database.RoomDatabaseFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Instant

/** What the user sees offline must be exactly what the server last said, to the cent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RoomWalletCacheTest {
    private object Plain : RoomDatabaseFactory {
        override fun createBuilder(
            encryptionKey: ByteArray,
            isProd: Boolean
        ) = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)

        override fun deleteDatabase() = Unit
    }

    private object Keys : EncryptionKeyProvider {
        override suspend fun getDatabaseKey() = ByteArray(32)

        override suspend fun getFieldEncryptionKey() = ByteArray(32)
    }

    private val cache = RoomWalletCache(
        DatabaseManager(Plain, Keys, CoroutineScope(SupervisorJob() + Dispatchers.IO), isProd = false),
        recentLimit = 2,
    )

    private fun transaction(
        id: String,
        minor: Long,
        currency: String,
        second: Long,
        note: String? = null,
    ): Transaction {
        val amount = Money(minor, Currency(currency))
        return Transaction(id, "Shop $id", "GROCERIES", amount, Instant.fromEpochSeconds(second), note)
    }

    @Test
    fun nothingIsShownBeforeTheFirstSave() = runBlocking { assertNull(cache.load()) }

    @Test
    fun aSnapshotComesBackUnchanged() =
        runBlocking {
            val saved = WalletSnapshot(
                accounts = listOf(Account(Money(1_284_250, Currency("USD"))), Account(Money(12_345, Currency("JPY")))),
                recent = listOf(
                    transaction("b", -1_234_567_890_123, "KWD", 200, note = "Rent"),
                    transaction("a", 1, "USD", 100),
                ),
            )
            cache.save(saved)

            val loaded = cache.load()!!
            assertEquals(saved.accounts.toSet(), loaded.accounts.toSet())
            assertEquals(saved.recent, loaded.recent)
        }

    @Test
    fun onlyTheNewestTransactionsAreShown() =
        runBlocking {
            val recent = (1L..5L).map { transaction("t$it", it, "USD", it) }
            cache.save(WalletSnapshot(listOf(Account(Money(1, Currency("USD")))), recent))

            assertEquals(listOf("t5", "t4"), cache.load()!!.recent.map { it.id })
        }
}
