package com.kmp.base.core.database

import androidx.room.useReaderConnection

/**
 * What the open database says about its own encryption, for the demo's Security tab.
 *
 * @property cipherVersion the answer to `PRAGMA cipher_version`: the SQLCipher build serving
 *   the connection, or null when the connection is plain SQLite.
 * @property plaintextHeader whether the file on disk starts with SQLite's plaintext magic
 *   ("SQLite format 3"); an encrypted file starts with random bytes instead. Null when the file
 *   could not be read.
 */
data class DatabaseEncryption(
    val cipherVersion: String?,
    val plaintextHeader: Boolean?
)

/** Reads at most [byteCount] bytes from the start of the file at [path]; null if unreadable. */
internal expect fun readFileHead(
    path: String,
    byteCount: Int
): ByteArray?

private val SQLITE_MAGIC = "SQLite format 3\u0000".encodeToByteArray()

internal fun isPlaintextSqliteHeader(head: ByteArray): Boolean {
    if (head.size < SQLITE_MAGIC.size) return false
    return head.copyOf(SQLITE_MAGIC.size).contentEquals(SQLITE_MAGIC)
}

internal suspend fun AppDatabase.cipherVersion(): String? =
    useReaderConnection { connection ->
        connection.usePrepared("PRAGMA cipher_version") { statement ->
            if (statement.step()) statement.getText(0).ifBlank { null } else null
        }
    }
