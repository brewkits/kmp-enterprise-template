package com.kmp.base.core.telemetry

import kotlinx.coroutines.flow.SharedFlow

/**
 * Monitors frame rendering performance to detect UI Jank (frame drops).
 *
 * A "Jank" occurs when a frame takes significantly longer than 16.6ms (60fps)
 * or 8.3ms (120fps) to render.
 */
public interface FrameProfiler {
    /**
     * Start monitoring frame times.
     * Emits the duration of each frame in milliseconds.
     */
    public fun start()

    /** Stop monitoring and release resources. */
    public fun stop()

    /**
     * Flow emitting frame durations (ms).
     * Collectors can filter this to detect jank (e.g. > 16ms).
     */
    public val frameTimeFlow: SharedFlow<Double>
}

public expect fun createFrameProfiler(): FrameProfiler
