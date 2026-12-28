package com.kmp.base.core.network.resilience

import com.kmp.base.core.logger.catching
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.RedirectResponseException
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.network.NoConnectivityException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock

class CircuitOpenException(
    message: String
) : Exception(message)

/**
 * Circuit breaker protecting downstream calls from cascading failures.
 *
 * States:
 *  - CLOSED (normal): requests pass through
 *  - OPEN (tripped): requests fail immediately with [CircuitOpenException]
 *  - HALF_OPEN (probing): one request is allowed to test recovery; others are blocked fast
 *
 * Transitions:
 *  - CLOSED → OPEN when [failureThreshold] consecutive failures occur
 *  - OPEN → HALF_OPEN after [resetTimeoutMs] has elapsed
 *  - HALF_OPEN → CLOSED on success; HALF_OPEN → OPEN on failure
 *
 * The [clock] parameter is injectable for deterministic time-travel testing.
 * Production callers use the default [Clock.System].
 */
class CircuitBreaker(
    val name: String,
    private val failureThreshold: Int = 5,
    private val resetTimeoutMs: Long = 60_000L,
    private val clock: Clock = Clock.System,
    // Neither a refused request nor a device without a network says the server is failing.
    private val failurePredicate: (Exception) -> Boolean = {
        it !is ClientRequestException && it !is RedirectResponseException && it !is NoConnectivityException
    }
) {
    enum class State { CLOSED, OPEN, HALF_OPEN }

    private val mutex = Mutex()
    private var state = State.CLOSED
    private var failureCount = 0
    private var lastFailureTimeMs = 0L

    // True while a HALF_OPEN probe is in flight — blocks additional concurrent probes.
    private var probeInFlight = false

    suspend fun currentState(): State =
        mutex.withLock {
            if (state == State.OPEN) {
                val elapsed = clock.now().toEpochMilliseconds() - lastFailureTimeMs
                if (elapsed >= resetTimeoutMs) {
                    state = State.HALF_OPEN
                    probeInFlight = false
                    AppLogger.d("CircuitBreaker[$name]", "OPEN → HALF_OPEN after ${elapsed}ms")
                }
            }
            state
        }

    /**
     * Runs [block] under the breaker. An exception counts as a failure according to the failure
     * predicate; [isFailure] marks results that are failures too, such as an HTTP 5xx response.
     */
    suspend fun <T> execute(
        isFailure: (T) -> Boolean = { false },
        block: suspend () -> T
    ): T {
        admit()

        return try {
            catching { block().also { if (isFailure(it)) onFailure() else onSuccess() } }
                .onFailure { failed(it) }
                .getOrThrow()
        } catch (e: CancellationException) {
            // Cancellation is not a service failure — do NOT trip the breaker. Release the probe so
            // the next attempt can retry; NonCancellable, or the lock would throw again first.
            withContext(NonCancellable) { releaseProbe() }
            throw e
        }
    }

    /** An uncounted failure must still end the probe, or a half-open breaker waits for it for ever. */
    private suspend fun failed(cause: Throwable) {
        val counts = cause !is CircuitOpenException && cause is Exception && failurePredicate(cause)
        if (counts) onFailure() else releaseProbe()
    }

    /** Throws unless the breaker lets this call through; a half-open breaker admits one probe. */
    private suspend fun admit() {
        val rejection = when (currentState()) {
            State.OPEN -> "is OPEN — request rejected"
            State.HALF_OPEN -> "is HALF_OPEN — probe already in flight".takeUnless { claimProbe() }
            State.CLOSED -> null
        }
        if (rejection != null) throw CircuitOpenException("Circuit [$name] $rejection")
    }

    private suspend fun claimProbe(): Boolean =
        mutex.withLock {
            val free = !probeInFlight
            probeInFlight = true
            free
        }

    private suspend fun releaseProbe() = mutex.withLock { probeInFlight = false }

    private suspend fun onSuccess() =
        mutex.withLock {
            if (state == State.HALF_OPEN) {
                AppLogger.i("CircuitBreaker[$name]", "HALF_OPEN → CLOSED (probe succeeded)")
            }
            failureCount = 0
            probeInFlight = false
            state = State.CLOSED
        }

    private suspend fun onFailure() =
        mutex.withLock {
            failureCount++
            lastFailureTimeMs = clock.now().toEpochMilliseconds()
            probeInFlight = false
            if (state == State.HALF_OPEN || failureCount >= failureThreshold) {
                AppLogger.w("CircuitBreaker[$name]", "→ OPEN after $failureCount failures")
                state = State.OPEN
            }
        }

    suspend fun reset() =
        mutex.withLock {
            failureCount = 0
            probeInFlight = false
            state = State.CLOSED
            AppLogger.d("CircuitBreaker[$name]", "manually reset → CLOSED")
        }
}
