package com.kmp.base.core.database.cipher

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.throwSQLiteException
import cnames.structs.sqlite3
import cnames.structs.sqlite3_stmt
import com.kmp.base.core.database.sqlcipher.SQLITE_MISUSE
import com.kmp.base.core.database.sqlcipher.SQLITE_OK
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_close_v2
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_errcode
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_errmsg16
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_get_autocommit
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_prepare16_v2
import kotlin.concurrent.Volatile
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UShortVar
import kotlinx.cinterop.allocPointerTo
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKStringFromUtf16
import kotlinx.cinterop.utf16
import kotlinx.cinterop.value

// Adapted from androidx.sqlite.driver.NativeSQLiteConnection (Apache 2.0), bound to the bundled
// SQLCipher symbols instead of the system libsqlite3.
@OptIn(ExperimentalForeignApi::class)
internal class SqlCipherConnection(
    internal val dbPointer: CPointer<sqlite3>
) : SQLiteConnection {
    @Volatile private var isClosed = false

    override fun inTransaction(): Boolean {
        throwIfClosed()
        return kmpsc_sqlite3_get_autocommit(dbPointer) == 0
    }

    override fun prepare(sql: String): SQLiteStatement =
        memScoped {
            throwIfClosed()
            val stmtPointer = allocPointerTo<sqlite3_stmt>()
            // Kotlin/Native strings are UTF-16.
            val sqlUtf16 = sql.utf16
            val resultCode = kmpsc_sqlite3_prepare16_v2(
                db = dbPointer,
                zSql = sqlUtf16,
                nByte = sqlUtf16.size,
                ppStmt = stmtPointer.ptr,
                pzTail = null
            )
            if (resultCode != SQLITE_OK) {
                throwSQLiteException(resultCode, dbPointer.errorMessage())
            }
            SqlCipherStatement(dbPointer, stmtPointer.value!!)
        }

    /** The connection's most recent result code, read before closing to classify a failure. */
    internal fun lastErrorCode(): Int = kmpsc_sqlite3_errcode(dbPointer)

    override fun close() {
        if (!isClosed) {
            isClosed = true
            kmpsc_sqlite3_close_v2(dbPointer)
        }
    }

    private fun throwIfClosed() {
        if (isClosed) throwSQLiteException(SQLITE_MISUSE, "connection is closed")
    }
}

@OptIn(ExperimentalForeignApi::class)
internal fun CPointer<sqlite3>.errorMessage(): String? {
    val utf16 = kmpsc_sqlite3_errmsg16(this) ?: return null
    return utf16.reinterpret<UShortVar>().toKStringFromUtf16()
}
