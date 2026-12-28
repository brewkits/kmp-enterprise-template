package com.kmp.base.core.database

import com.kmp.base.core.common.security.EncryptionKeyProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * [isDatabaseCorruptionError] decides whether the recovery path DELETES the user's database, so
 * both directions matter: a false negative bricks the app on every launch, a false positive wipes
 * data that was still recoverable.
 */
@RunWith(RobolectricTestRunner::class)
class DatabaseRecoveryTest {
    @Test
    fun `key mismatch is unrecoverable, even when wrapped`() {
        val e = DatabaseKeyMismatchException("other device's key")
        assertTrue(isDatabaseCorruptionError(e))
        assertTrue(isDatabaseCorruptionError(RuntimeException("open failed", e)))
    }

    @Test
    fun `a failed encryption migration is never deletable, whatever its cause says`() {
        val notADatabase = RuntimeException("Error code: 26, message: file is not a database (SQLITE_NOTADB)")
        val e = DatabaseEncryptionMigrationException("could not encrypt", notADatabase)
        assertFalse(isDatabaseCorruptionError(e))
        assertFalse(isDatabaseCorruptionError(IllegalStateException("wrapped", e)))
    }

    @Test
    fun `genuine corruption messages are recognised`() {
        listOf(
            "database disk image is malformed (corrupt)",
            "file is not a database: SQLITE_NOTADB",
            "Could not decrypt"
        ).forEach { assertTrue(isDatabaseCorruptionError(RuntimeException(it)), it) }
    }

    @Test
    fun `transient failures are not corruption`() {
        listOf(
            RuntimeException("database is locked"),
            RuntimeException("out of memory"),
            RuntimeException("unable to open database file"),
            UnsatisfiedLinkError("dlopen failed: library libsqlcipher.so not found"),
            IllegalStateException("Cannot access database on the main thread")
        ).forEach { assertFalse(isDatabaseCorruptionError(it), it.message) }
    }

    @Test
    fun `key mismatch deletes the database once and rebuilds it`() {
        val factory = FakeFactory(firstFailure = DatabaseKeyMismatchException("other device's key"))

        val db = getAppDatabase(factory, ByteArray(32), isProd = true)

        assertEquals(1, factory.deletions)
        assertEquals(2, factory.builds)
        db.close()
    }

    @Test
    fun `failed encryption migration propagates and deletes nothing`() {
        val failure = DatabaseEncryptionMigrationException("could not encrypt; original kept")
        val factory = FakeFactory(firstFailure = failure)

        val thrown = assertFailsWith<DatabaseEncryptionMigrationException> {
            getAppDatabase(factory, ByteArray(32), isProd = true)
        }

        assertSame(failure, thrown)
        assertEquals(0, factory.deletions, "the original database must never be deleted")
    }

    /** Fails the first [createBuilder] call with [firstFailure], then builds in memory. */
    @Test
    fun `a failed open is retried instead of being cached`() =
        runBlocking {
            // Broken until the test says otherwise: the manager starts opening in its constructor, so
            // "fail the first request only" raced with the first getDatabase() call.
            var keystoreAvailable = false
            val keys = object : EncryptionKeyProvider {
                override suspend fun getDatabaseKey(): ByteArray {
                    check(keystoreAvailable) { "keystore temporarily unavailable" }
                    return ByteArray(32)
                }

                override suspend fun getFieldEncryptionKey() = ByteArray(32) { 1 }
            }
            val factory = FakeFactory(firstFailure = null)
            val manager = DatabaseManager(factory, keys, CoroutineScope(SupervisorJob()), isProd = false)

            assertFailsWith<IllegalStateException> { manager.getDatabase() }
            keystoreAvailable = true
            manager.getDatabase()

            assertEquals(0, factory.deletions)
        }

    private class FakeFactory(
        private val firstFailure: Throwable?
    ) : RoomDatabaseFactory {
        var builds = 0
        var deletions = 0

        override fun createBuilder(
            encryptionKey: ByteArray,
            isProd: Boolean
        ): RoomDatabase.Builder<AppDatabase> {
            builds++
            if (builds == 1) firstFailure?.let { throw it }
            return Room
                .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
                .allowMainThreadQueries()
        }

        override fun deleteDatabase() {
            deletions++
        }
    }
}
