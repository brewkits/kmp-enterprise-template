package com.kmp.base.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DatabaseIndexTest {
    companion object {
        private const val TEST_DB = "index-test.db"
    }

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun `outbox createdAt index exists in schema v2`() {
        val db = helper.createDatabase(TEST_DB, 2)
        val indexes = queryIndexNames(db, "outbox")
        db.close()

        assert(indexes.any { it.contains("createdAt") }) {
            "Expected index on outbox.createdAt, found: $indexes"
        }
    }

    @Test
    fun `outbox type_retryCount index exists in schema v2`() {
        val db = helper.createDatabase(TEST_DB, 2)
        val indexes = queryIndexNames(db, "outbox")
        db.close()

        assert(
            indexes.any {
                (it.contains("type") && it.contains("retryCount")) || it.contains("type_retryCount")
            }
        ) {
            "Expected composite index on outbox(type, retryCount), found: $indexes"
        }
    }

    @Test
    fun `migration 1 to 2 creates outbox indexes`() {
        helper.createDatabase(TEST_DB, 1)

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            2,
            true,
            AppMigrations.MIGRATION_1_2
        )

        val indexes = queryIndexNames(db, "outbox")
        db.close()

        assert(indexes.any { it.contains("createdAt") }) {
            "createdAt index missing after migration 1→2"
        }
        assert(indexes.size >= 2) {
            "Expected at least 2 indexes on outbox after migration 1→2, found: $indexes"
        }
    }

    private fun queryIndexNames(
        db: androidx.sqlite.db.SupportSQLiteDatabase,
        tableName: String
    ): List<String> {
        val cursor = db.query(
            "SELECT name FROM sqlite_master WHERE type='index' AND tbl_name=?",
            arrayOf(tableName)
        )
        val names = mutableListOf<String>()
        while (cursor.moveToNext()) names += cursor.getString(0)
        cursor.close()
        return names
    }
}
