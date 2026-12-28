package com.kmp.base.core.logger

import kotlin.coroutines.cancellation.CancellationException

/**
 * [runCatching] for the places where any failure must become a value: a server call, a plug-in,
 * a platform API that throws whatever it likes. Unlike [runCatching] it lets coroutine
 * cancellation through, which must never be treated as a failure, and fatal errors
 * (out of memory, missing class), which nobody here can handle.
 */
inline fun <T> catching(block: () -> T): Result<T> {
    val result = runCatching(block)
    val failure = result.exceptionOrNull()
    if (failure is CancellationException || (failure != null && failure !is Exception)) throw failure
    return result
}
