package com.kmp.base.core.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Shares one call between everybody who asks for the same key while it is running: one HTTP
 * request, many results. The entry goes away when the call ends, so a later one starts fresh.
 */
internal class InFlightRequests {
    private val mutex = Mutex()

    // A shared request belongs to no single caller: started in a caller's scope, cancelling that
    // caller also failed everyone else waiting for the same response.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val running = mutableMapOf<String, Deferred<NetworkResult<*>>>()

    suspend fun <T> share(
        key: String,
        call: suspend () -> NetworkResult<T>,
    ): NetworkResult<T> {
        // Checked and registered under one lock; the call itself runs outside it.
        val shared = mutex.withLock {
            running.getOrPut(key) { scope.async { removingWhenDone(key, call) } }
        }
        @Suppress("UNCHECKED_CAST") // The key names the call, so it also fixes the result type.
        return shared.await() as NetworkResult<T>
    }

    private suspend fun <T> removingWhenDone(
        key: String,
        call: suspend () -> NetworkResult<T>,
    ): NetworkResult<T> =
        try {
            call()
        } finally {
            mutex.withLock { running.remove(key) }
        }
}
