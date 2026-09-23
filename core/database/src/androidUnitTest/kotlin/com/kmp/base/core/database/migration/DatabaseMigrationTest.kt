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
}
