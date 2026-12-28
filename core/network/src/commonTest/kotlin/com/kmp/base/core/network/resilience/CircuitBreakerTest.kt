@file:OptIn(ExperimentalAtomicApi::class)

package com.kmp.base.core.network.resilience

import com.kmp.base.core.network.NoConnectivityException
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Controllable clock for deterministic time-travel testing.
 *
 * Advance [currentMillis] to simulate the passage of time without real sleeps.
 * Every call to [now] returns an Instant constructed from [currentMillis].
 */
private class FakeClock(
    initialMillis: Long = 0L
) : Clock {
    var currentMillis: Long = initialMillis

    override fun now(): Instant = Instant.fromEpochMilliseconds(currentMillis)

    fun advance(ms: Long) {
        currentMillis += ms
    }
}

class CircuitBreakerTest {
    // ── Helper ─────────────────────────────────────────────────────────────────

    /** Trip the circuit by injecting exactly [failureThreshold] failures. */
    private suspend fun CircuitBreaker.trip(failureThreshold: Int) {
        repeat(failureThreshold) {
            runCatching { execute<Unit> { error("boom") } }
        }
    }

    @Test
    fun `a device without a network does not open the circuit`() =
        runTest {
            val cb = CircuitBreaker("test", failureThreshold = 2)
            repeat(5) { runCatching { cb.execute<Unit> { throw NoConnectivityException() } } }
            assertEquals(CircuitBreaker.State.CLOSED, cb.currentState())
        }

    @Test
    fun `a probe ended by an uncounted exception lets the next call probe again`() =
        runTest {
            val clock = FakeClock()
            val cb = CircuitBreaker("test", failureThreshold = 1, resetTimeoutMs = 1_000L, clock = clock)
            cb.trip(1)
            clock.advance(1_000L)
            runCatching { cb.execute<Unit> { throw NoConnectivityException() } }

            assertEquals("ok", cb.execute { "ok" })
            assertEquals(CircuitBreaker.State.CLOSED, cb.currentState())
        }

    // ── Initial state ──────────────────────────────────────────────────────────

    @Test
    fun `starts CLOSED and passes requests through`() =
        runTest {
            val cb = CircuitBreaker("test", failureThreshold = 3)
            assertEquals(CircuitBreaker.State.CLOSED, cb.currentState())
            assertEquals("ok", cb.execute { "ok" })
        }

    // ── CLOSED → OPEN ──────────────────────────────────────────────────────────

    @Test
    fun `does not open before failureThreshold is reached`() =
        runTest {
            val cb = CircuitBreaker("test", failureThreshold = 3)

            repeat(2) { runCatching { cb.execute<Unit> { error("down") } } }

            assertEquals(CircuitBreaker.State.CLOSED, cb.currentState())
        }

    @Test
    fun `opens exactly at failureThreshold consecutive failures`() =
        runTest {
            val cb = CircuitBreaker("test", failureThreshold = 3)
            cb.trip(3)
            assertEquals(CircuitBreaker.State.OPEN, cb.currentState())
        }

    @Test
    fun `success resets failure counter — partial failures do not accumulate`() =
        runTest {
            val cb = CircuitBreaker("test", failureThreshold = 3)

            repeat(2) { runCatching { cb.execute<Unit> { error("down") } } }
            cb.execute { "reset" } // success resets count
            repeat(2) { runCatching { cb.execute<Unit> { error("down") } } }

            // Only 2 consecutive failures after the reset — still CLOSED.
            assertEquals(CircuitBreaker.State.CLOSED, cb.currentState())
        }

    // ── OPEN state ─────────────────────────────────────────────────────────────

    @Test
    fun `OPEN rejects requests with CircuitOpenException`() =
        runTest {
            val cb = CircuitBreaker("test", failureThreshold = 2)
            cb.trip(2)

            val ex = assertFailsWith<CircuitOpenException> { cb.execute { "not reached" } }
            assertTrue(ex.message!!.contains("OPEN"))
        }

    @Test
    fun `OPEN does not execute the block at all`() =
        runTest {
            val cb = CircuitBreaker("test", failureThreshold = 2)
            cb.trip(2)

            var blockExecuted = false
            runCatching { cb.execute { blockExecuted = true } }

            assertFalse(blockExecuted, "Block must not run when circuit is OPEN")
        }

    // ── OPEN → HALF_OPEN (time travel) ─────────────────────────────────────────

    @Test
    fun `stays OPEN before resetTimeout elapses`() =
        runTest {
            val clock = FakeClock()
            val cb = CircuitBreaker("test", failureThreshold = 2, resetTimeoutMs = 1_000, clock = clock)
            cb.trip(2)

            clock.advance(999) // 1ms short of the timeout
            assertEquals(CircuitBreaker.State.OPEN, cb.currentState())
        }

    @Test
    fun `transitions to HALF_OPEN exactly at resetTimeout`() =
        runTest {
            val clock = FakeClock()
            val cb = CircuitBreaker("test", failureThreshold = 2, resetTimeoutMs = 1_000, clock = clock)
            cb.trip(2)

            clock.advance(1_000) // exactly at the timeout
            assertEquals(CircuitBreaker.State.HALF_OPEN, cb.currentState())
        }

    @Test
    fun `transitions to HALF_OPEN after timeout passes`() =
        runTest {
            val clock = FakeClock()
            val cb = CircuitBreaker("test", failureThreshold = 2, resetTimeoutMs = 1_000, clock = clock)
            cb.trip(2)

            clock.advance(5_000) // well past the timeout
            assertEquals(CircuitBreaker.State.HALF_OPEN, cb.currentState())
        }

    // ── HALF_OPEN → CLOSED ─────────────────────────────────────────────────────

    @Test
    fun `HALF_OPEN closes on successful probe`() =
        runTest {
            val clock = FakeClock()
            val cb = CircuitBreaker("test", failureThreshold = 2, resetTimeoutMs = 1_000, clock = clock)
            cb.trip(2)
            clock.advance(1_000)
            assertEquals(CircuitBreaker.State.HALF_OPEN, cb.currentState())

            val result = cb.execute { "probe ok" }
            assertEquals("probe ok", result)
            assertEquals(CircuitBreaker.State.CLOSED, cb.currentState())
        }

    // ── HALF_OPEN → OPEN ──────────────────────────────────────────────────────

    @Test
    fun `HALF_OPEN reopens on probe failure`() =
        runTest {
            val clock = FakeClock()
            val cb = CircuitBreaker("test", failureThreshold = 2, resetTimeoutMs = 1_000, clock = clock)
            cb.trip(2)
            clock.advance(1_000)
            assertEquals(CircuitBreaker.State.HALF_OPEN, cb.currentState())

            runCatching { cb.execute<Unit> { error("probe failed") } }
            assertEquals(CircuitBreaker.State.OPEN, cb.currentState())
        }

    // ── HALF_OPEN: concurrent probe isolation ──────────────────────────────────

    @Test
    fun `HALF_OPEN allows only one probe — concurrent callers are blocked fast`() =
        runTest(UnconfinedTestDispatcher()) {
            val clock = FakeClock()
            val cb = CircuitBreaker("test", failureThreshold = 2, resetTimeoutMs = 1_000, clock = clock)
            cb.trip(2)
            clock.advance(1_000)
            assertEquals(CircuitBreaker.State.HALF_OPEN, cb.currentState())

            // A gate that pauses the first probe mid-execution so other coroutines
            // can see probeInFlight = true and be rejected before the probe completes.
            val probeGate = CompletableDeferred<Unit>()
            val networkCallCount = AtomicInt(0)

            // Probe 1: starts with UnconfinedTestDispatcher, suspends at probeGate.await().
            val probe1 = async {
                runCatching {
                    cb.execute {
                        networkCallCount.incrementAndFetch()
                        probeGate.await() // suspend here — other coroutines run now
                        "probe ok"
                    }
                }
            }

            // Probes 2–5: run while probe1 is suspended (probeInFlight = true).
            val others = (2..5)
                .map {
                    async {
                        runCatching {
                            cb.execute {
                                networkCallCount.incrementAndFetch()
                                "other"
                            }
                        }
                    }
                }.awaitAll()

            // Release probe1 and let it close the circuit.
            probeGate.complete(Unit)
            probe1.await()

            assertEquals(1, networkCallCount.load(), "Only the first probe must reach the network")
            val openExceptions = others.filter { it.exceptionOrNull() is CircuitOpenException }
            assertEquals(4, openExceptions.size, "Other 4 callers must get CircuitOpenException")
            assertEquals(CircuitBreaker.State.CLOSED, cb.currentState())
        }

    // ── CancellationException: must NOT trip the breaker ──────────────────────

    @Test
    fun `cancelled probe does not count as failure — circuit stays HALF_OPEN`() =
        runTest {
            val clock = FakeClock()
            val cb = CircuitBreaker("test", failureThreshold = 2, resetTimeoutMs = 1_000, clock = clock)
            cb.trip(2)
            clock.advance(1_000)
            assertEquals(CircuitBreaker.State.HALF_OPEN, cb.currentState())

            // Simulate a coroutine cancellation during the probe.
            val job = launch {
                runCatching { cb.execute<Unit> { throw CancellationException("user cancelled") } }
            }
            job.join()

            // Should be HALF_OPEN again (probe flag reset), not OPEN.
            assertEquals(CircuitBreaker.State.HALF_OPEN, cb.currentState())
        }

    // ── Manual reset ──────────────────────────────────────────────────────────

    @Test
    fun `manual reset restores CLOSED regardless of current state`() =
        runTest {
            val cb = CircuitBreaker("test", failureThreshold = 2)
            cb.trip(2)
            assertEquals(CircuitBreaker.State.OPEN, cb.currentState())

            cb.reset()
            assertEquals(CircuitBreaker.State.CLOSED, cb.currentState())
            assertEquals("restored", cb.execute { "restored" })
        }

    // ── Full cycle ─────────────────────────────────────────────────────────────

    @Test
    fun `full CLOSED-OPEN-HALF_OPEN-CLOSED cycle`() =
        runTest {
            val clock = FakeClock()
            val cb = CircuitBreaker("cycle", failureThreshold = 2, resetTimeoutMs = 1_000, clock = clock)

            // Phase 1: Normal traffic (CLOSED)
            cb.execute { "ok" }
            assertEquals(CircuitBreaker.State.CLOSED, cb.currentState())

            // Phase 2: Failures trip it (OPEN)
            cb.trip(2)
            assertEquals(CircuitBreaker.State.OPEN, cb.currentState())

            // Phase 3: Blocked while in timeout window
            assertFailsWith<CircuitOpenException> { cb.execute { "blocked" } }

            // Phase 4: Time passes → HALF_OPEN
            clock.advance(1_000)
            assertEquals(CircuitBreaker.State.HALF_OPEN, cb.currentState())

            // Phase 5: Successful probe closes it
            cb.execute { "recovered" }
            assertEquals(CircuitBreaker.State.CLOSED, cb.currentState())

            // Phase 6: Normal traffic resumes
            assertEquals("normal", cb.execute { "normal" })
        }
}
