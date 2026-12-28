package com.kmp.base.core.database

import java.io.File

internal actual fun readFileHead(
    path: String,
    byteCount: Int
): ByteArray? =
    runCatching {
        File(path).inputStream().use { input ->
            val buffer = ByteArray(byteCount)
            val read = input.read(buffer)
            if (read <= 0) null else buffer.copyOf(read)
        }
    }.getOrNull()
