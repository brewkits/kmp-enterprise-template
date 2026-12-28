package com.kmp.base.core.telemetry

import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

private const val JANK_THRESHOLD_MS = 17.0 // > 16.6ms = dropped frame at 60fps
private const val MS_PER_SECOND = 1000.0
private const val FPS_WINDOW_SIZE = 60 // sliding window of 60 frames

/**
 * High-level performance monitor that listens to [FrameProfiler] events
 * and reports UI jank to the telemetry system.
 *
 * Lifecycle: call [start] once when the app becomes active, [stop] when it goes background.
 * [start] is idempotent — calling it while already running is a no-op.
 * [stop] cancels all running collector coroutines to prevent dangling jobs in [appScope].
 */
public class PerformanceMonitor(
    private val profiler: FrameProfiler,
    private val appScope: CoroutineScope,
) {
    private val _averageFps = MutableStateFlow(60.0)
    public val averageFps: StateFlow<Double> = _averageFps.asStateFlow()

    // Tracks all coroutines launched by start() so stop() can cancel them cleanly.
    // Without this, every start() call leaks two collectors into appScope forever.
    private var monitorJob: Job? = null

    public fun start() {
        if (monitorJob?.isActive == true) return // idempotent — guard against double-start
        AppLogger.d("PerformanceMonitor", "Starting frame monitoring")
        profiler.start()

        monitorJob = appScope.launch {
            // Jank detection — reports frames slower than 60fps threshold
            launch {
                profiler.frameTimeFlow
                    .filter { it > JANK_THRESHOLD_MS }
                    .collect { duration -> reportJank(duration) }
            }

            // FPS calculation — sliding window average over last N frames
            launch {
                val window = mutableListOf<Double>()
                profiler.frameTimeFlow.collect { duration ->
                    window.add(duration)
                    if (window.size > FPS_WINDOW_SIZE) window.removeAt(0)
                    if (window.size == FPS_WINDOW_SIZE) {
                        _averageFps.value = MS_PER_SECOND / window.average()
                    }
                }
            }
        }
    }

    public fun stop() {
        profiler.stop()
        // Cancel the collector coroutines so they don't linger in appScope after stop().
        // Failing to cancel means every start/stop cycle adds orphaned collectors.
        monitorJob?.cancel()
        monitorJob = null
        AppLogger.d("PerformanceMonitor", "Frame monitoring stopped")
    }

    private fun reportJank(durationMs: Double) {
        AppLogger.w("PerformanceMonitor", "JANK: ${durationMs.toInt()}ms frame, limit $JANK_THRESHOLD_MS")
        val jankTrace = AppTracer.start("ui_jank")
        jankTrace.setAttribute("duration_ms", durationMs.toString())
        jankTrace.end()
    }
}
