package com.kmp.base.core.telemetry

import android.view.Choreographer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

internal class AndroidFrameProfiler :
    FrameProfiler,
    Choreographer.FrameCallback {
    private val _frameTimeFlow = MutableSharedFlow<Double>(extraBufferCapacity = 60)
    public override val frameTimeFlow: kotlinx.coroutines.flow.SharedFlow<Double> = _frameTimeFlow.asSharedFlow()

    private var lastFrameTimeNanos: Long = 0
    private var isRunning = false

    public override fun start() {
        if (isRunning) return
        isRunning = true
        lastFrameTimeNanos = 0
        Choreographer.getInstance().postFrameCallback(this)
    }

    public override fun stop() {
        isRunning = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    public override fun doFrame(frameTimeNanos: Long) {
        if (!isRunning) return

        if (lastFrameTimeNanos != 0L) {
            val durationMs = (frameTimeNanos - lastFrameTimeNanos) / NANOS_PER_MS
            _frameTimeFlow.tryEmit(durationMs)
        }
        lastFrameTimeNanos = frameTimeNanos
        Choreographer.getInstance().postFrameCallback(this)
    }
}

private const val NANOS_PER_MS = 1_000_000.0

public actual fun createFrameProfiler(): FrameProfiler = AndroidFrameProfiler()
