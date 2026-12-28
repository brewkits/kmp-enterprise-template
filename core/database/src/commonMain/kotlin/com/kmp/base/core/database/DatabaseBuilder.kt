package com.kmp.base.core.database

import com.kmp.base.core.logger.catching
import com.kmp.base.core.logger.AppLogger
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/**
 * Shared database constants
 */
object DatabaseConstants {
    const val DATABASE_NAME = "kmp_base.db"

    /**
     * Current schema version — must stay in sync with the [version] parameter in
     * the @Database annotation on [AppDatabase].
     *
     * Bump by 1 for every schema change and add a matching [Migration] entry in
     * [AppMigrations] before shipping — never skip a version.
     */
    const val DATABASE_VERSION = 5
}

/**
 * All Room schema migrations, in ascending version order.
 *
 * Migration naming convention: MIGRATION_X_Y where X = old version, Y = new version.
 *
 * Template for the next migration:
 * ```kotlin
 * val MIGRATION_1_2 = object : Migration(1, 2) {
 *     override fun migrate(connection: SQLiteConnection) {
 *         connection.execSQL("ALTER TABLE conversations ADD COLUMN newColumn TEXT NOT NULL DEFAULT ''")
 *     }
 * }
 * ```
 */
object AppMigrations {
    /**
     * v1 → v2: Add indexes on outbox(createdAt) and outbox(type, retryCount)
     * to speed up ORDER BY and future WHERE filters on the outbox table.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(connection: androidx.sqlite.SQLiteConnection) {
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS index_outbox_createdAt ON outbox (createdAt)"
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS index_outbox_type_retryCount ON outbox (type, retryCount)"
            )
        }
    }

    /** v2 → v3: Add cache_metadata table for TTL-aware networkBoundResource. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(connection: androidx.sqlite.SQLiteConnection) {
            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS cache_metadata (
                    cacheKey TEXT NOT NULL PRIMARY KEY,
                    cachedAt INTEGER NOT NULL,
                    ttlMs INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    /** v3 → v4: Add nextRetryAt + conflictStrategy to outbox; new nextRetryAt index. */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(connection: androidx.sqlite.SQLiteConnection) {
            connection.execSQL(
                "ALTER TABLE outbox ADD COLUMN nextRetryAt INTEGER NOT NULL DEFAULT 0"
            )
            connection.execSQL(
                "ALTER TABLE outbox ADD COLUMN conflictStrategy TEXT NOT NULL DEFAULT 'LAST_WRITE_WINS'"
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS index_outbox_nextRetryAt ON outbox (nextRetryAt)"
            )
        }
    }

    /** v4 → v5: the wallet's offline copy (accounts and recent transactions). */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(connection: androidx.sqlite.SQLiteConnection) {
            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS wallet_accounts (
                    currency TEXT NOT NULL PRIMARY KEY,
                    balanceMinor INTEGER NOT NULL
                )
                """.trimIndent()
            )
            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS wallet_transactions (
                    id TEXT NOT NULL PRIMARY KEY,
                    title TEXT NOT NULL,
                    category TEXT NOT NULL,
                    amountMinor INTEGER NOT NULL,
                    currency TEXT NOT NULL,
                    timestampMillis INTEGER NOT NULL,
                    note TEXT
                )
                """.trimIndent()
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS index_wallet_transactions_timestampMillis " +
                    "ON wallet_transactions (timestampMillis)"
            )
        }
    }

    /** Ordered list of all migrations. Pass to addMigrations() in [getAppDatabase]. */
    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
}

/**
 * Creates and configures AppDatabase using a platform-specific factory.
 *
 * Driver and encryption are configured inside each factory:
 * - Android: SQLCipher SupportFactory (AES-256-CBC, hardware-backed key in Keystore)
 * - iOS:     bundled SQLCipher (SqlCipherDriver, CommonCrypto) + NSFileProtection as defence in depth
 *
 * Migration policy:
 * - [fallbackToDestructiveMigration] is **controlled by isProd**:
 *     - If `isProd = true`: Disabled. A missing migration triggers a crash. Better to fail than lose live data.
 *     - If `isProd = false`: Enabled. Databases are wiped on schema change to speed up dev.
 *
 * Corruption recovery:
 * - If the database file cannot be opened due to decryption failure or file corruption
 *   (e.g., the hardware Keystore/Secure Enclave key was rotated after a biometric change
 *   or OS upgrade), [RoomDatabaseFactory.deleteDatabase] is called to wipe the corrupted
 *   files and a fresh empty database is created. The user will need to re-authenticate.
 */
fun getAppDatabase(
    factory: RoomDatabaseFactory,
    encryptionKey: ByteArray,
    isProd: Boolean
): AppDatabase {
    fun buildDb() =
        factory
            .createBuilder(encryptionKey, isProd)
            .setQueryCoroutineContext(Dispatchers.IO)
            // DB OPTIMIZATION: Enable Write-Ahead Logging (WAL) for better concurrent performance.
            // This allows multiple readers and one writer to work simultaneously without blocking.
            .setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()

    return catching { buildDb() }.getOrElse { e ->
        if (isDatabaseCorruptionError(e)) {
            // Hardware key was rotated (biometric change, OS upgrade) or the file is corrupt.
            // Wipe the database and restart with a clean slate. Local data is lost.
            //
            // This is destructive and irreversible, so it must never happen silently — an
            // unexplained empty database is close to impossible to diagnose after the fact.
            AppLogger.e(
                "DatabaseBuilder",
                "Database classified as unrecoverable — DELETING ALL LOCAL DATA and recreating. " +
                    "Cause: ${e::class.simpleName}: ${e.message}",
                e
            )
            factory.deleteDatabase()
            buildDb()
        } else {
            throw e
        }
    }
}

/**
 * Returns true when [e] indicates a decryption failure or file corruption — scenarios
 * where deleting and recreating the database is the correct recovery path.
 *
 * We match on exception class names and message substrings rather than exact types to
 * avoid adding platform-specific SQLCipher/SQLite imports to commonMain.
 */
internal fun isDatabaseCorruptionError(e: Throwable): Boolean {
    val message = e.message ?: ""
    val causeStr = e.cause?.toString() ?: ""
    val className = e::class.simpleName ?: ""

    val chain = generateSequence(e) { it.cause }
    return when {
        // A failed plaintext-to-encrypted conversion leaves the original intact on purpose;
        // treating it as corruption would delete exactly the data the conversion preserves.
        chain.any { it is DatabaseEncryptionMigrationException } -> false

        // Typed rather than string-matched: the iOS driver's messages ("Error code: 26, message:
        // file is not a database") match none of the corruption substrings, which left a key mismatch
        // (e.g. a backup restored onto a new device) permanently unrecoverable.
        chain.any { it is DatabaseKeyMismatchException } -> true

        else -> message.matchesCorruption() || causeStr.matchesCorruption() || className.matchesCorruption()
    }
}

// Every string added here grants permission to DELETE ALL LOCAL DATA, so the list must
// stay narrow and describe genuine, unrecoverable corruption only.
//
// "out of memory" / "SQLiteOutOfMemoryException" were previously included and have been
// removed: memory pressure is transient and says nothing about the integrity of the file
// on disk. A single OOM while opening the database would have wiped it permanently.
// "unable to open" and "UnsatisfiedLinkError" are excluded for the same reason: a full disk, a
// permission problem or a missing native library leave the file itself intact.
private fun String.matchesCorruption() =
    contains("corrupt", ignoreCase = true) ||
        contains("SQLiteDatabaseCorrupt", ignoreCase = true) ||
        contains("decrypt", ignoreCase = true) ||
        contains("SQLITE_NOTADB", ignoreCase = true)
