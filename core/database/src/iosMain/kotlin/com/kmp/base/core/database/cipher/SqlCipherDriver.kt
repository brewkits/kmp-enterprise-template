package com.kmp.base.core.database.cipher

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.throwSQLiteException
import cnames.structs.sqlite3
import com.kmp.base.core.database.DatabaseEncryptionMigrationException
import com.kmp.base.core.database.DatabaseKeyMismatchException
import com.kmp.base.core.database.sqlcipher.SQLITE_NOTADB
import com.kmp.base.core.database.sqlcipher.SQLITE_OK
import com.kmp.base.core.database.sqlcipher.SQLITE_OPEN_CREATE
import com.kmp.base.core.database.sqlcipher.SQLITE_OPEN_READWRITE
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_close_v2
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_extended_result_codes
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_open_v2
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.allocPointerTo
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value

/**
 * Room [SQLiteDriver] backed by the SQLCipher copy bundled in this module (see
 * `src/nativeInterop/sqlcipher`). Every connection is keyed before it is handed to Room, and
 * opening fails rather than silently falling back to an unencrypted database.
 *
 * Room opens several connections (one writer plus readers in WAL mode), which is why the key is
 * applied in [open] and not once per database.
 *
 * The key is used in SQLCipher's raw-key form (`x'<hex>'`): it is already a 256-bit random
 * secret from the Keychain, so the PBKDF2 passphrase derivation would only add startup cost.
 */
@OptIn(ExperimentalForeignApi::class)
public class SqlCipherDriver(
    key: ByteArray
) : SQLiteDriver {
    init {
        require(key.size == KEY_SIZE_BYTES) { "SQLCipher raw key must be $KEY_SIZE_BYTES bytes" }
    }

    private val rawKeyLiteral: String = rawKeyLiteral(key)

    override fun open(fileName: String): SQLiteConnection {
        val connection = openConnection(fileName)
        try {
            connection.applyKey(rawKeyLiteral)
        } catch (
            // Cleanup-and-rethrow: whatever failed, the native handle must not leak.
            @Suppress("TooGenericExceptionCaught") e: Throwable
        ) {
            val notADatabase = (connection.lastErrorCode() and PRIMARY_RESULT_CODE_MASK) == SQLITE_NOTADB
            connection.close()
            throw if (notADatabase) classifyNotADatabase(fileName, e) else e
        }
        return connection
    }

    internal companion object {
        const val KEY_SIZE_BYTES = 32
        private const val PRIMARY_RESULT_CODE_MASK = 0xFF

        /**
         * SQLITE_NOTADB means the key does not decrypt the file, but the right response depends
         * on what the file is, and only one answer permits deleting it:
         * - ENCRYPTED: written under a different key, e.g. restored from an iCloud backup onto a
         *   new device, where the device-only Keychain key does not exist. The data can never be
         *   decrypted again; [DatabaseKeyMismatchException] lets the recovery path recreate the
         *   database instead of failing on every launch.
         * - PLAINTEXT: the migration did not run; deleting would lose the user's data.
         * - anything else (unreadable, truncated): unknown, so never deletable.
         */
        private fun classifyNotADatabase(
            fileName: String,
            cause: Throwable
        ): Throwable =
            when (databaseFileState(fileName)) {
                DatabaseFileState.ENCRYPTED -> {
                    DatabaseKeyMismatchException("Database is encrypted with a key this device no longer has.", cause)
                }

                DatabaseFileState.PLAINTEXT -> {
                    DatabaseEncryptionMigrationException("Plaintext database opened unmigrated; not deleting.", cause)
                }

                else -> {
                    cause
                }
            }

        /** `x'<64 hex chars>'`: SQLCipher's syntax for a raw key, bypassing the passphrase KDF. */
        fun rawKeyLiteral(key: ByteArray): String = "x'" + key.toHexString() + "'"

        /**
         * Opens a connection with no key. Only for [SqlCipherMigration], which has to read the
         * legacy plaintext database once in order to encrypt it.
         */
        fun openConnection(fileName: String): SqlCipherConnection =
            memScoped {
                val dbPointer = allocPointerTo<sqlite3>()
                val openCode = kmpsc_sqlite3_open_v2(
                    filename = fileName,
                    ppDb = dbPointer.ptr,
                    flags = SQLITE_OPEN_READWRITE or SQLITE_OPEN_CREATE,
                    zVfs = null
                )
                val db = dbPointer.value
                if (openCode != SQLITE_OK || db == null) {
                    // sqlite3_open_v2 allocates a handle even on failure; it must still be closed.
                    db?.let { kmpsc_sqlite3_close_v2(it) }
                    throwSQLiteException(openCode, "Could not open $fileName")
                }
                val codesResult = kmpsc_sqlite3_extended_result_codes(db, 1)
                if (codesResult != SQLITE_OK) {
                    kmpsc_sqlite3_close_v2(db)
                    throwSQLiteException(codesResult, null)
                }
                SqlCipherConnection(db)
            }
    }
}

/**
 * Keys the connection, proves SQLCipher (not plain SQLite) is the library in use, and forces the
 * key to be checked against the file now rather than on Room's first query.
 */
internal fun SQLiteConnection.applyKey(rawKeyLiteral: String) {
    // PRAGMA arguments cannot be bound; the literal is hex produced by rawKeyLiteral, never user input.
    prepare("PRAGMA key = \"$rawKeyLiteral\"").use { it.step() }

    // Fail closed: if a build ever links plain SQLite, PRAGMA key is silently ignored and the
    // database would be written unencrypted. cipher_version only exists in SQLCipher.
    val cipherVersion = prepare("PRAGMA cipher_version").use { if (it.step()) it.getText(0) else "" }
    check(cipherVersion.isNotEmpty()) {
        "SQLCipher is not active (PRAGMA cipher_version returned nothing); refusing to open an unencrypted database."
    }

    // SQLCipher only validates the key when the first page is read.
    prepare("SELECT count(*) FROM sqlite_master").use { it.step() }
}
