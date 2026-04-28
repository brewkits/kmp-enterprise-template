package com.kmp.base.core.common.analytics

import com.kmp.base.core.logger.AppLogger

private const val TAG = "Analytics"

/**
 * [AnalyticsTracker] implementation that writes events to [AppLogger].
 *
 * Use in DEV / DEMO / STAGING builds where a real analytics backend
 * (Firebase, Mixpanel, Amplitude) is not configured yet.
 *
 * Production builds should swap this for a real tracker via DI.
 */
public class LoggingAnalyticsTracker : AnalyticsTracker {
    public override fun track(event: AnalyticsEvent) {
        AppLogger.d(TAG, "EVENT [typed]: ${event.toEventName()} | params=${event.toParams()}")
    }

    public override fun logEvent(
        name: String,
        params: Map<String, Any>?
    ) {
        AppLogger.d(TAG, "EVENT: $name | params=$params")
    }

    public override fun setUserProperty(
        name: String,
        value: String
    ) {
        AppLogger.d(TAG, "SET_PROPERTY: $name=$value")
    }

    public override fun setUserId(userId: String?) {
        AppLogger.d(TAG, "SET_USER_ID: $userId")
    }
}

/**
 * [AnalyticsBridge] backed by an [AnalyticsTracker] composite.
 *
 * This is the recommended production implementation — it forwards all
 * bridge calls to a configurable list of trackers (e.g., Firebase + Mixpanel).
 */
public class TrackerBackedAnalyticsBridge(
    private val tracker: AnalyticsTracker
) : AnalyticsBridge {
    public override fun logEvent(
        name: String,
        params: Map<String, Any>
    ) {
        tracker.logEvent(name, params)
    }

    public override fun logError(
        message: String,
        throwable: Throwable?
    ) {
        val params = buildMap<String, Any> {
            put("message", message)
            throwable?.let { put("exception", it::class.simpleName ?: "Unknown") }
        }
        tracker.logEvent("app_error", params)
    }
}
