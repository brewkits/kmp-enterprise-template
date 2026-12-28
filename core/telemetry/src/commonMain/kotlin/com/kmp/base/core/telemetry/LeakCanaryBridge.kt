package com.kmp.base.core.telemetry

/**
 * A bridge to allow low-level modules (like core:common) to register objects for leak tracking
 * without depending on the full telemetry module.
 */
public object LeakCanaryBridge {
    private var tracker: LeakTracker? = null

    public fun init(tracker: LeakTracker) {
        this.tracker = tracker
    }

    /**
     * Start watching [instance] for leaks.
     */
    public fun watch(
        instance: Any,
        name: String
    ) {
        tracker?.watch(instance, name)
    }
}
