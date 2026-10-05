package com.kmp.base.core.database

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
            "unable to open database file",
            "file is not a database: SQLITE_NOTADB",
            "Could not decrypt"
        ).forEach { assertTrue(isDatabaseCorruptionError(RuntimeException(it)), it) }
    }

    @Test
    fun `transient failures are not corruption`() {
        listOf(
            RuntimeException("database is locked"),
            RuntimeException("out of memory"),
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
    private class FakeFactory(
        private val firstFailure: Throwable
    ) : RoomDatabaseFactory {
        var builds = 0
        var deletions = 0

        override fun createBuilder(
            encryptionKey: ByteArray,
            isProd: Boolean
        ): RoomDatabase.Builder<AppDatabase> {
            builds++
            if (builds == 1) throw firstFailure
            return Room
                .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
                .allowMainThreadQueries()
        }

        override fun deleteDatabase() {
            deletions++
        }
    }
}
