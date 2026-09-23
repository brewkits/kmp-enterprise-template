package com.kmp.base.core.network.resilience

import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.RedirectResponseException
import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val failurePredicate: (Exception) -> Boolean = {
        it !is ClientRequestException && it !is RedirectResponseException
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

    suspend fun <T> execute(block: suspend () -> T): T {
        val currentState = currentState()
        when {
            currentState == State.OPEN -> {
                throw CircuitOpenException("Circuit [$name] is OPEN — request rejected")
            }

            // HALF_OPEN: allow only one probe through; block all concurrent callers fast.
            currentState == State.HALF_OPEN -> {
                val allowProbe = mutex.withLock {
                    if (probeInFlight) {
                        false
                    } else {
                        probeInFlight = true
                        true
                    }
                }
                if (!allowProbe) throw CircuitOpenException("Circuit [$name] is HALF_OPEN — probe already in flight")
            }

            else -> {}
        }

        return try {
            val result = block()
            onSuccess()
            result
        } catch (e: CancellationException) {
            // Cancellation is not a service failure — do NOT trip the breaker.
            // Reset the probe flag so the next attempt can retry.
            mutex.withLock { probeInFlight = false }
            throw e
        } catch (e: Exception) {
            if (e !is CircuitOpenException && failurePredicate(e)) {
                onFailure()
            }
            throw e
        }
    }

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
