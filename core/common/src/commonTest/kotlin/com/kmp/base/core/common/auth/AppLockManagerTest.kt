package com.kmp.base.core.common.auth

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * A controllable [TimeSource] for deterministic time-travel in tests.
 * Advance [currentMs] to simulate elapsed time without sleeping.
 */
private class FakeTimeSource : TimeSource {
    var currentMs: Long = 0L

    override fun markNow(): kotlin.time.TimeMark = FakeTimeMark(currentMs, this)

    private class FakeTimeMark(
        private val markedAt: Long,
        private val source: FakeTimeSource,
    ) : kotlin.time.TimeMark {
        override fun elapsedNow(): Duration = (source.currentMs - markedAt).coerceAtLeast(0L).milliseconds
    }
}

class AppLockManagerTest {
    @Test
    fun `does not lock when foreground returns immediately`() =
        runTest {
            val time = FakeTimeSource()
            val manager = AppLockManager(lockTimeoutSeconds = 300L, timeSource = time)

            manager.onBackground()
            time.currentMs += 1_000L // 1 second — well under 5 min
            manager.onForeground()

            assertFalse(manager.isLocked.value)
        }

    @Test
    fun `locks when background duration exceeds timeout`() =
        runTest {
            val time = FakeTimeSource()
            val manager = AppLockManager(lockTimeoutSeconds = 300L, timeSource = time)

            manager.onBackground()
            time.currentMs += 301_000L // 301 seconds — just over 5 min
            manager.onForeground()

            assertTrue(manager.isLocked.value)
        }

    @Test
    fun `does not lock at exactly the timeout boundary`() =
        runTest {
            val time = FakeTimeSource()
            val manager = AppLockManager(lockTimeoutSeconds = 300L, timeSource = time)

            manager.onBackground()
            time.currentMs += 299_999L // 299.999 seconds — still under
            manager.onForeground()

            assertFalse(manager.isLocked.value)
        }

    @Test
    fun `unlock clears lock state`() =
        runTest {
            val manager = AppLockManager()
            manager.lock()
            assertTrue(manager.isLocked.value)

            manager.unlock()
            assertFalse(manager.isLocked.value)
        }

    @Test
    fun `manual lock works independently of background lifecycle`() =
        runTest {
            val manager = AppLockManager()
            assertFalse(manager.isLocked.value)

            manager.lock()
            assertTrue(manager.isLocked.value)
        }

    @Test
    fun `onForeground without prior onBackground does nothing`() =
        runTest {
            val manager = AppLockManager()
            manager.onForeground()
            assertFalse(manager.isLocked.value)
        }

    @Test
    fun `custom timeout is respected`() =
        runTest {
            val time = FakeTimeSource()
            val manager = AppLockManager(lockTimeoutSeconds = 60L, timeSource = time) // 1-minute lock

            manager.onBackground()
            time.currentMs += 61_000L // 61 seconds — over 1 min
            manager.onForeground()

            assertTrue(manager.isLocked.value)
        }
}
