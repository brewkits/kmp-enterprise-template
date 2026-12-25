package com.kmp.base.core.database.migration

import android.database.Cursor
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.kmp.base.core.database.AppDatabase
import com.kmp.base.core.database.AppMigrations
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Migration tests for [AppDatabase].
 *
 * ## How to add a test when bumping the DB version
 *
 * 1. Add a `Migration` to [AppMigrations] (see `DatabaseBuilder.kt` for the template).
 * 2. Bump [AppDatabase.version] and [DatabaseConstants.DATABASE_VERSION] together.
 * 3. Copy the template block at the bottom of this file and fill in:
 *    - Old/new version numbers
 *    - Data written before migration that must survive it
 *
 * ## iOS note
 *
 * Room KMP uses BundledSQLiteDriver on iOS, which can behave differently from the JVM
 * SQLite in subtle ways (e.g. INTEGER vs INT affinity, AUTOINCREMENT handling).
 * Always run a smoke-test migration on a real iOS Simulator after writing the SQL,
 * not just on the JVM test here.
 */
@RunWith(RobolectricTestRunner::class)
internal class DatabaseMigrationTest {
    companion object {
        private const val TEST_DB_NAME = "migration-test.db"
    }

    /**
     * [MigrationTestHelper] loads the exported schema JSON from `core/database/schemas/`.
     * On open it validates that the runtime identity hash matches the JSON — any entity
     * field change without a version bump will fail here, catching schema drift early.
     */
    @get:Rule
    internal val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    // ─── Baseline ─────────────────────────────────────────────────────────────

    /**
     * Verifies that version 1 can be created cleanly.
     * MigrationTestHelper validates the identity hash against the JSON schema on open;
     * if any entity field changed without a version bump, this test will throw.
     */
    @Test
    internal fun `schema version 1 opens cleanly`() {
        helper.createDatabase(TEST_DB_NAME, 1).close()
    }

    @Test
    internal fun `schema version 2 opens cleanly`() {
        helper.createDatabase(TEST_DB_NAME, 2).close()
    }

    @Test
    internal fun `migration 1 to 2 succeeds and validates schema`() {
        helper.createDatabase(TEST_DB_NAME, 1)
        // runMigrationsAndValidate re-opens the DB, runs migrations, and checks identity hash
        helper
            .runMigrationsAndValidate(
                TEST_DB_NAME,
                2,
                true,
                AppMigrations.MIGRATION_1_2
            ).close()
    }

    @Test
    internal fun `migration 1 to 2 preserves existing outbox rows`() {
        val db = helper.createDatabase(TEST_DB_NAME, 1)
        db.execSQL(
            "INSERT INTO outbox (type, payload, createdAt, retryCount) VALUES ('SYNC', '{}', 1000, 0)"
        )
        db.close()

        val migratedDb = helper.runMigrationsAndValidate(
            TEST_DB_NAME,
            2,
            true,
            AppMigrations.MIGRATION_1_2
        )
        val cursor = migratedDb.query("SELECT COUNT(*) FROM outbox")
        cursor.moveToFirst()
        val count = cursor.getInt(0)
        cursor.close()
        migratedDb.close()

        assertTrue("Existing rows must survive migration 1→2", count == 1)
    }

    /**
     * Verifies that all expected tables are present in schema v1.
     */
    @Test
    internal fun `schema version 1 contains all expected tables`() {
        val db = helper.createDatabase(TEST_DB_NAME, 1)
        val tables = mutableSetOf<String>()

        val cursor: Cursor = db.query(
            "SELECT name FROM sqlite_master WHERE type='table'" +
                " AND name NOT LIKE 'android_%'" +
                " AND name NOT LIKE 'sqlite_%'" +
                " AND name NOT LIKE 'room_%'",
            emptyArray<Any?>()
        )
        while (cursor.moveToNext()) {
            tables.add(cursor.getString(0))
        }
        cursor.close()
        db.close()

        assertTrue("Table 'users' missing", "users" in tables)
        assertTrue("Table 'outbox' missing", "outbox" in tables)
    }

    // ─── Current version ──────────────────────────────────────────────────────
    // There is no exported 3.json, so 2→3 and 3→4 are validated as a chain against 4.json, the
    // schema the app ships. Every install upgrading from v1 or v2 runs exactly this chain.

    @Test
    internal fun `migration 2 to 4 validates against the shipped schema and keeps outbox rows`() {
        val db = helper.createDatabase(TEST_DB_NAME, 2)
        db.execSQL("INSERT INTO outbox (type, payload, createdAt, retryCount) VALUES ('SYNC', '{}', 1000, 2)")
        db.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB_NAME,
            4,
            true,
            AppMigrations.MIGRATION_2_3,
            AppMigrations.MIGRATION_3_4
        )
        val cursor = migrated.query("SELECT retryCount, nextRetryAt, conflictStrategy FROM outbox")
        assertTrue("Row lost in migration 2→4", cursor.moveToFirst())
        val retryCount = cursor.getInt(0)
        val nextRetryAt = cursor.getLong(1)
        val strategy = cursor.getString(2)
        cursor.close()
        migrated.close()

        assertTrue("retryCount changed", retryCount == 2)
        assertTrue("new column default for nextRetryAt", nextRetryAt == 0L)
        assertTrue("new column default for conflictStrategy", strategy == "LAST_WRITE_WINS")
    }

    @Test
    internal fun `every migration from version 1 reaches the shipped schema`() {
        helper.createDatabase(TEST_DB_NAME, 1).close()

        helper
            .runMigrationsAndValidate(TEST_DB_NAME, 5, true, *AppMigrations.ALL)
            .close()
    }

    @Test
    internal fun `migration 4 to 5 adds the wallet tables and keeps the outbox`() {
        helper.createDatabase(TEST_DB_NAME, 4).apply {
            execSQL(
                "INSERT INTO outbox (type, payload, createdAt, retryCount, nextRetryAt, conflictStrategy) " +
                    "VALUES ('SEND_MESSAGE', '{}', 1, 0, 0, 'LAST_WRITE_WINS')"
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB_NAME, 5, true, AppMigrations.MIGRATION_4_5)
        migrated.execSQL("INSERT INTO wallet_accounts (currency, balanceMinor) VALUES ('USD', 1284250)")
        val outbox = migrated.query("SELECT COUNT(*) FROM outbox")
        outbox.moveToFirst()
        val wallet = migrated.query("SELECT balanceMinor FROM wallet_accounts WHERE currency = 'USD'")
        wallet.moveToFirst()
        assertTrue("outbox row lost in migration 4→5", outbox.getInt(0) == 1)
        assertTrue("wallet_accounts not writable", wallet.getLong(0) == 1_284_250L)
        outbox.close()
        wallet.close()
        migrated.close()
    }

    @Test
    internal fun `migrations cover every step up to the current version`() {
        val steps = AppMigrations.ALL.map { it.startVersion to it.endVersion }
        val expected = (1 until com.kmp.base.core.database.DatabaseConstants.DATABASE_VERSION).map { it to it + 1 }
        assertTrue("Missing or extra migration steps: $steps", steps == expected)
    }
}
