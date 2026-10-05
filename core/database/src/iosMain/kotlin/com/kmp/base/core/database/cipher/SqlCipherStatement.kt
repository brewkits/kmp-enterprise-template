package com.kmp.base.core.database.cipher

import androidx.sqlite.SQLiteStatement
import androidx.sqlite.throwSQLiteException
import cnames.structs.sqlite3
import cnames.structs.sqlite3_stmt
import com.kmp.base.core.database.sqlcipher.SQLITE_DONE
import com.kmp.base.core.database.sqlcipher.SQLITE_MISUSE
import com.kmp.base.core.database.sqlcipher.SQLITE_NOMEM
import com.kmp.base.core.database.sqlcipher.SQLITE_NULL
import com.kmp.base.core.database.sqlcipher.SQLITE_OK
import com.kmp.base.core.database.sqlcipher.SQLITE_RANGE
import com.kmp.base.core.database.sqlcipher.SQLITE_ROW
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_bind_blob
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_bind_double
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_bind_int64
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_bind_null
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_bind_text16
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_clear_bindings
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_column_blob
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_column_bytes
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_column_count
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_column_double
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_column_int64
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_column_name16
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_column_text16
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_column_type
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_errcode
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_finalize
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_reset
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_step
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_stmt_busy
import com.kmp.base.core.database.sqlcipher.kmpsc_transient
import kotlin.concurrent.Volatile
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UShortVar
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toCValues
import kotlinx.cinterop.toKStringFromUtf16
import kotlinx.cinterop.utf16

// Adapted from androidx.sqlite.driver.NativeSQLiteStatement (Apache 2.0), bound to the bundled
// SQLCipher symbols instead of the system libsqlite3.
// The function count is fixed by the SQLiteStatement interface.
@Suppress("TooManyFunctions")
@OptIn(ExperimentalForeignApi::class)
internal class SqlCipherStatement(
    private val dbPointer: CPointer<sqlite3>,
    private val stmtPointer: CPointer<sqlite3_stmt>
) : SQLiteStatement {
    @Volatile private var isClosed = false

    override fun bindBlob(
        index: Int,
        value: ByteArray
    ) {
        throwIfClosed()
        check(kmpsc_sqlite3_bind_blob(stmtPointer, index, value.toCValues(), value.size, kmpsc_transient()))
    }

    override fun bindLong(
        index: Int,
        value: Long
    ) {
        throwIfClosed()
        check(kmpsc_sqlite3_bind_int64(stmtPointer, index, value))
    }

    override fun bindDouble(
        index: Int,
        value: Double
    ) {
        throwIfClosed()
        check(kmpsc_sqlite3_bind_double(stmtPointer, index, value))
    }

    override fun bindText(
        index: Int,
        value: String
    ) {
        throwIfClosed()
        // utf16 is zero-terminated; the byte length passed excludes the terminator.
        val valueUtf16 = value.utf16
        check(kmpsc_sqlite3_bind_text16(stmtPointer, index, valueUtf16, valueUtf16.size - 1, kmpsc_transient()))
    }

    override fun bindNull(index: Int) {
        throwIfClosed()
        check(kmpsc_sqlite3_bind_null(stmtPointer, index))
    }

    override fun getText(index: Int): String {
        throwIfNotReadable(index)
        // sqlite3_column_text16 results, even empty strings, are always zero-terminated.
        val value = kmpsc_sqlite3_column_text16(stmtPointer, index)
        if (value == null) throwIfOutOfMemory()
        return value!!.reinterpret<UShortVar>().toKStringFromUtf16()
    }

    override fun getLong(index: Int): Long {
        throwIfNotReadable(index)
        return kmpsc_sqlite3_column_int64(stmtPointer, index)
    }

    override fun getBlob(index: Int): ByteArray {
        throwIfNotReadable(index)
        val blob = kmpsc_sqlite3_column_blob(stmtPointer, index)
        if (blob == null) throwIfOutOfMemory()
        val size = kmpsc_sqlite3_column_bytes(stmtPointer, index)
        if (size == 0) throwIfOutOfMemory()
        return if (blob != null && size > 0) blob.readBytes(size) else ByteArray(0)
    }

    override fun getDouble(index: Int): Double {
        throwIfNotReadable(index)
        return kmpsc_sqlite3_column_double(stmtPointer, index)
    }

    override fun isNull(index: Int): Boolean = getColumnType(index) == SQLITE_NULL

    override fun getColumnType(index: Int): Int {
        throwIfNotReadable(index)
        return kmpsc_sqlite3_column_type(stmtPointer, index)
    }

    override fun getColumnCount(): Int {
        throwIfClosed()
        return kmpsc_sqlite3_column_count(stmtPointer)
    }

    override fun getColumnName(index: Int): String {
        throwIfClosed()
        throwIfInvalidColumn(index)
        val namePointer = kmpsc_sqlite3_column_name16(stmtPointer, index) ?: throw OutOfMemoryError()
        return namePointer.reinterpret<UShortVar>().toKStringFromUtf16()
    }

    override fun step(): Boolean {
        throwIfClosed()
        return when (val resultCode = kmpsc_sqlite3_step(stmtPointer)) {
            SQLITE_ROW -> true
            SQLITE_DONE -> false
            else -> throwSQLiteException(resultCode, dbPointer.errorMessage())
        }
    }

    override fun reset() {
        throwIfClosed()
        check(kmpsc_sqlite3_reset(stmtPointer))
    }

    override fun clearBindings() {
        throwIfClosed()
        check(kmpsc_sqlite3_clear_bindings(stmtPointer))
    }

    override fun close() {
        if (!isClosed) {
            isClosed = true
            kmpsc_sqlite3_finalize(stmtPointer)
        }
    }

    private fun check(resultCode: Int) {
        if (resultCode != SQLITE_OK) throwSQLiteException(resultCode, dbPointer.errorMessage())
    }

    private fun throwIfClosed() {
        if (isClosed) throwSQLiteException(SQLITE_MISUSE, "statement is closed")
    }

    private fun throwIfNotReadable(index: Int) {
        throwIfClosed()
        if (kmpsc_sqlite3_stmt_busy(stmtPointer) == 0) throwSQLiteException(SQLITE_MISUSE, "no row")
        throwIfInvalidColumn(index)
    }

    private fun throwIfInvalidColumn(index: Int) {
        if (index < 0 || index >= getColumnCount()) {
            throwSQLiteException(SQLITE_RANGE, "column index out of range")
        }
    }

    private fun throwIfOutOfMemory() {
        if (kmpsc_sqlite3_errcode(dbPointer) == SQLITE_NOMEM) throw OutOfMemoryError()
    }
}
