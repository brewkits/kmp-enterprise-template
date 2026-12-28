package com.kmp.base.core.telemetry

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import platform.QuartzCore.CADisplayLink
import platform.Foundation.NSRunLoop
import platform.Foundation.NSDefaultRunLoopMode
import platform.darwin.NSObject
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCAction
import platform.objc.sel_registerName

internal class IosFrameProfiler : FrameProfiler {
    private val _frameTimeFlow = MutableSharedFlow<Double>(extraBufferCapacity = 60)
    public override val frameTimeFlow: kotlinx.coroutines.flow.SharedFlow<Double> = _frameTimeFlow.asSharedFlow()

    private var displayLink: CADisplayLink? = null

    // Hold a strong reference so ARC doesn't collect the target while displayLink is alive
    private var displayLinkTarget: DisplayLinkTarget? = null

    @OptIn(ExperimentalForeignApi::class)
    public override fun start() {
        if (displayLink != null) return

        val target = DisplayLinkTarget { duration ->
            _frameTimeFlow.tryEmit(duration * MS_PER_SECOND)
        }
        displayLinkTarget = target

        displayLink = CADisplayLink.displayLinkWithTarget(
            target = target,
            // @ObjCAction registers the method in the Obj-C runtime under this selector name.
            // Without it, CADisplayLink fires but the selector can't resolve → crash.
            selector = sel_registerName("onFrame:")
        )
        displayLink?.addToRunLoop(NSRunLoop.mainRunLoop, NSDefaultRunLoopMode)
    }

    public override fun stop() {
        displayLink?.invalidate()
        displayLink = null
        displayLinkTarget = null
    }

    private class DisplayLinkTarget(
        private val callback: (Double) -> Unit
    ) : NSObject() {
        // @ObjCAction (requires BetaInteropApi opt-in) exposes this method to the
        // Objective-C runtime under the exact selector name used in displayLinkWithTarget.
        // Without this annotation the selector is unrecognised at runtime → crash.
        @OptIn(BetaInteropApi::class)
        @ObjCAction
        fun onFrame(link: CADisplayLink) {
            callback(link.duration)
        }
    }
}

private const val MS_PER_SECOND = 1000.0

public actual fun createFrameProfiler(): FrameProfiler = IosFrameProfiler()
