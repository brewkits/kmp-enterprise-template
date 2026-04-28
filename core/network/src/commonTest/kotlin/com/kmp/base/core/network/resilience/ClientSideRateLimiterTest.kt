package com.kmp.base.core.network.resilience

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClientSideRateLimiterTest {
    @Test
    fun `allows attempts under the threshold`() =
        runTest {
            val limiter = ClientSideRateLimiter("test", maxAttempts = 3, windowMs = 60_000)

            assertTrue(limiter.checkAndRecord(), "Attempt 1 should be allowed")
            assertTrue(limiter.checkAndRecord(), "Attempt 2 should be allowed")
            assertTrue(limiter.checkAndRecord(), "Attempt 3 should be allowed")
        }

    @Test
    fun `blocks when threshold is reached`() =
        runTest {
            val limiter = ClientSideRateLimiter("test", maxAttempts = 3, windowMs = 60_000)

            repeat(3) { limiter.checkAndRecord() }

            assertFalse(limiter.checkAndRecord(), "4th attempt should be blocked")
        }

    @Test
    fun `remainingAttempts decrements correctly`() =
        runTest {
            val limiter = ClientSideRateLimiter("test", maxAttempts = 5, windowMs = 60_000)

            assertEquals(5, limiter.remainingAttempts())
            limiter.checkAndRecord()
            assertEquals(4, limiter.remainingAttempts())
            limiter.checkAndRecord()
            assertEquals(3, limiter.remainingAttempts())
        }

    @Test
    fun `manual reset allows new attempts`() =
        runTest {
            val limiter = ClientSideRateLimiter("test", maxAttempts = 2, windowMs = 60_000)

            repeat(2) { limiter.checkAndRecord() }
            assertFalse(limiter.checkAndRecord())

            limiter.reset()
            assertTrue(limiter.checkAndRecord(), "After reset, attempts should be allowed again")
        }

    @Test
    fun `remainingCooldownMs returns 0 when not throttled`() =
        runTest {
            val limiter = ClientSideRateLimiter("test", maxAttempts = 5, windowMs = 60_000)

            assertEquals(0L, limiter.remainingCooldownMs())
        }

    @Test
    fun `remainingCooldownMs returns positive when throttled`() =
        runTest {
            val limiter = ClientSideRateLimiter("test", maxAttempts = 2, windowMs = 60_000)

            repeat(2) { limiter.checkAndRecord() }

            assertTrue(limiter.remainingCooldownMs() > 0L, "Should have remaining cooldown when rate-limited")
        }

    @Test
    fun `expired window entries are pruned`() =
        runTest {
            // Window of 0ms means all previous entries are immediately expired
            val limiter = ClientSideRateLimiter("test", maxAttempts = 2, windowMs = 0L)

            repeat(2) { limiter.checkAndRecord() }

            // After window expires all entries should be pruned on next call
            assertTrue(limiter.checkAndRecord(), "Old entries should be pruned after window expires")
        }
}
