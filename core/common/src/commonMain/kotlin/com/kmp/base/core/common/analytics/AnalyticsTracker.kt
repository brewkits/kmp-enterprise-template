package com.kmp.base.core.common.analytics

/**
 * Type-safe analytics interface.
 *
 * Prefer [track] over [logEvent] for new code — typed events prevent typos and enforce schema.
 * [logEvent] is kept for backward compat with existing callers and platform SDK adapters.
 */
public interface AnalyticsTracker {
    /**
     * Track a typed [AnalyticsEvent]. Serialization to event name + params is handled by
     * the event itself via [AnalyticsEvent.toEventName] / [AnalyticsEvent.toParams].
     */
    public fun track(event: AnalyticsEvent) {
        logEvent(event.toEventName(), event.toParams())
    }

    public fun logEvent(
        name: String,
        params: Map<String, Any>? = null
    )

    public fun setUserProperty(
        name: String,
        value: String
    )

    public fun setUserId(userId: String?)
}

/**
 * Composite tracker — forwards to multiple analytics providers simultaneously.
 * Typical setup: CompositeAnalyticsTracker(listOf(FirebaseTracker(), MixpanelTracker()))
 */
public class CompositeAnalyticsTracker(
    private val trackers: List<AnalyticsTracker>
) : AnalyticsTracker {
    public override fun track(event: AnalyticsEvent) {
        trackers.forEach { it.track(event) }
    }

    public override fun logEvent(
        name: String,
        params: Map<String, Any>?
    ) {
        trackers.forEach { it.logEvent(name, params) }
    }

    public override fun setUserProperty(
        name: String,
        value: String
    ) {
        trackers.forEach { it.setUserProperty(name, value) }
    }

    public override fun setUserId(userId: String?) {
        trackers.forEach { it.setUserId(userId) }
    }
}
