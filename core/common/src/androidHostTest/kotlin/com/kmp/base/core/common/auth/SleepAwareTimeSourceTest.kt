package com.kmp.base.core.common.auth

import android.os.SystemClock
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SleepAwareTimeSourceTest {
    @Test
    fun `the app locks after time that only the elapsed-realtime clock saw`() {
        val lock = AppLockManager(timeSource = sleepAwareTimeSource())
        lock.onBackground()

        ShadowSystemClock.advanceBy(Duration.ofMinutes(10))
        lock.onForeground()

        assertTrue(lock.isLocked.value, "elapsedRealtime is ${SystemClock.elapsedRealtime()}")
    }
}
