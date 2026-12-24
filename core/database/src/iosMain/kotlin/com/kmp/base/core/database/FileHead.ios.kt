package com.kmp.base.core.database

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread

@OptIn(ExperimentalForeignApi::class)
internal actual fun readFileHead(
    path: String,
    byteCount: Int
): ByteArray? {
    val file = fopen(path, "rb") ?: return null
    return try {
        val buffer = ByteArray(byteCount)
        val read = buffer.usePinned { fread(it.addressOf(0), 1u, byteCount.toULong(), file) }.toInt()
        if (read <= 0) null else buffer.copyOf(read)
    } finally {
        fclose(file)
    }
}
