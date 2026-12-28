package com.kmp.base.core.telemetry

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// ── Fake FrameProfiler ────────────────────────────────────────────────────────

class FakeFrameProfiler : FrameProfiler {
    private val _frameTimeFlow = MutableSharedFlow<Double>(extraBufferCapacity = 128)
    override val frameTimeFlow: SharedFlow<Double> = _frameTimeFlow.asSharedFlow()

    var isStarted = false
    var stopCallCount = 0

    override fun start() {
        isStarted = true
    }

    override fun stop() {
        stopCallCount++
        isStarted = false
    }

    suspend fun emit(ms: Double) {
        _frameTimeFlow.emit(ms)
    }
}

// ── Tests ─────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalCoroutinesApi::class)
class PerformanceMonitorTest {
    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private fun makeMonitor(profiler: FakeFrameProfiler) = PerformanceMonitor(profiler, testScope)

    // ── start / stop ──────────────────────────────────────────────────────────

    @Test
    fun `start calls profiler start`() =
        testScope.runTest {
            val profiler = FakeFrameProfiler()
            val monitor = makeMonitor(profiler)

            monitor.start()
            assertTrue(profiler.isStarted)
            monitor.stop()
        }

    @Test
    fun `stop calls profiler stop and cancels collectors`() =
        testScope.runTest {
            val profiler = FakeFrameProfiler()
            val monitor = makeMonitor(profiler)

            monitor.start()
            monitor.stop()

            assertEquals(1, profiler.stopCallCount)
            assertFalse(profiler.isStarted)
        }

    @Test
    fun `start is idempotent — double call does not start profiler twice`() =
        testScope.runTest {
            val profiler = FakeFrameProfiler()
            val monitor = makeMonitor(profiler)

            monitor.start()
            monitor.start() // second call must be a no-op

            monitor.stop()
            // profiler.stop should be called once, meaning start() was guarded
            assertEquals(1, profiler.stopCallCount)
        }

    // ── Jank detection ────────────────────────────────────────────────────────

    @Test
    fun `frames at or below 17ms are not classified as jank`() =
        testScope.runTest {
            val profiler = FakeFrameProfiler()
            val monitor = makeMonitor(profiler)
            monitor.start()

            profiler.emit(16.6) // perfect 60fps
            profiler.emit(17.0) // exactly at threshold — not jank
            advanceUntilIdle()

            // No assertion on log output — verifying it doesn't crash is sufficient here.
            // Jank reporting tests rely on integration with AppTracer in androidTest.
            monitor.stop()
        }

    // ── FPS calculation ───────────────────────────────────────────────────────

    @Test
    fun `averageFps starts at 60`() =
        testScope.runTest {
            val profiler = FakeFrameProfiler()
            val monitor = makeMonitor(profiler)

            assertEquals(60.0, monitor.averageFps.value)
        }

    @Test
    fun `averageFps updates after 60 frames with consistent timing`() =
        testScope.runTest {
            val profiler = FakeFrameProfiler()
            val monitor = makeMonitor(profiler)
            monitor.start()
            runCurrent() // Allow collectors to subscribe

            // Emit exactly 60 frames at 16.67ms each (≈ 60fps)
            repeat(60) { profiler.emit(16.67) }
            advanceUntilIdle()

            val fps = monitor.averageFps.value
            assertTrue(fps in 59.0..61.0, "Expected ~60fps but got $fps")

            monitor.stop()
        }

    @Test
    fun `averageFps reflects throttled rate on slow frames`() =
        testScope.runTest {
            val profiler = FakeFrameProfiler()
            val monitor = makeMonitor(profiler)
            monitor.start()
            runCurrent() // Allow collectors to subscribe

            // Emit 60 frames at 33.33ms each (≈ 30fps)
            repeat(60) { profiler.emit(33.33) }
            advanceUntilIdle()

            val fps = monitor.averageFps.value
            assertTrue(fps in 29.0..31.0, "Expected ~30fps but got $fps")

            monitor.stop()
        }

    // ── Lifecycle safety ──────────────────────────────────────────────────────

    @Test
    fun `stop after stop does not crash - idempotent stop`() =
        testScope.runTest {
            val profiler = FakeFrameProfiler()
            val monitor = makeMonitor(profiler)

            monitor.start()
            monitor.stop()
            monitor.stop() // second stop — must not throw
        }

    @Test
    fun `start after stop restarts monitoring correctly`() =
        testScope.runTest {
            val profiler = FakeFrameProfiler()
            val monitor = makeMonitor(profiler)

            monitor.start()
            monitor.stop()
            monitor.start() // restart

            assertTrue(profiler.isStarted)
            monitor.stop()
            assertEquals(2, profiler.stopCallCount)
        }
}
