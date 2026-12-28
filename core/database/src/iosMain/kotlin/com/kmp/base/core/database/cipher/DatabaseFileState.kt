package com.kmp.base.core.database.cipher

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.closeFile
import platform.Foundation.fileHandleForReadingAtPath
import platform.Foundation.readDataOfLength
import platform.posix.memcpy

/** What is on disk at a database path, judged from the 16-byte file header alone. */
internal enum class DatabaseFileState { MISSING, EMPTY, PLAINTEXT, ENCRYPTED, UNREADABLE }

/** Every SQLite 3 file starts with this header; a SQLCipher file starts with random salt. */
private val PLAINTEXT_HEADER = "SQLite format 3\u0000".encodeToByteArray()

/**
 * Decisions that can delete data must distinguish "encrypted" from "could not read": a file
 * locked by Data Protection or with a truncated header is UNREADABLE, never ENCRYPTED.
 */
@OptIn(ExperimentalForeignApi::class)
internal fun databaseFileState(path: String): DatabaseFileState {
    val header = NSFileHandle.fileHandleForReadingAtPath(path)?.let { readHeader(it) }
    return when {
        !NSFileManager.defaultManager.fileExistsAtPath(path) -> DatabaseFileState.MISSING
        header == null -> DatabaseFileState.UNREADABLE
        header.isEmpty() -> DatabaseFileState.EMPTY
        header.contentEquals(PLAINTEXT_HEADER) -> DatabaseFileState.PLAINTEXT
        header.size < PLAINTEXT_HEADER.size -> DatabaseFileState.UNREADABLE
        else -> DatabaseFileState.ENCRYPTED
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun readHeader(handle: NSFileHandle): ByteArray =
    try {
        val data = handle.readDataOfLength(PLAINTEXT_HEADER.size.toULong())
        ByteArray(data.length.toInt()).also { bytes ->
            if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        }
    } finally {
        handle.closeFile()
    }
