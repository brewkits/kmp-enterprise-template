package com.kmp.base.core.common.analytics

import kotlin.test.Test
import kotlin.test.assertEquals

class AnalyticsTrackerTest {
    private class Recorder : AnalyticsTracker {
        val events = mutableListOf<Pair<String, Map<String, Any>?>>()
        val properties = mutableListOf<String>()

        override fun logEvent(
            name: String,
            params: Map<String, Any>?
        ) {
            events += name to params
        }

        override fun setUserProperty(
            name: String,
            value: String
        ) {
            properties += "$name=$value"
        }

        override fun setUserId(userId: String?) {
            properties += "id=$userId"
        }
    }

    // The event names and parameter keys are a contract with the dashboards that read them.
    @Test
    fun `typed events keep their names and parameters`() {
        val cases = listOf(
            AnalyticsEvent.UserLoggedIn(LoginMethod.PASSWORD, 5) to
                ("user_logged_in" to mapOf("method" to "PASSWORD", "duration_ms" to 5L)),
            AnalyticsEvent.LoginFailed(LoginMethod.SSO, "r") to
                ("login_failed" to mapOf("method" to "SSO", "reason" to "r")),
            AnalyticsEvent.UserLoggedOut to ("user_logged_out" to emptyMap()),
            AnalyticsEvent.RateLimitTriggered("s", 9) to
                ("rate_limit_triggered" to mapOf("screen" to "s", "remaining_cooldown_sec" to 9L)),
            AnalyticsEvent.ScreenViewed("home") to ("screen_viewed" to mapOf("screen_name" to "home")),
            AnalyticsEvent.ScreenViewed("home", "push") to
                ("screen_viewed" to mapOf("screen_name" to "home", "source" to "push")),
            AnalyticsEvent.DeepLinkOpened("r") to ("deep_link_opened" to mapOf("route" to "r")),
            AnalyticsEvent.MarketItemViewed("AAPL", EntryPoint.SEARCH) to
                ("market_item_viewed" to mapOf("symbol" to "AAPL", "source" to "SEARCH")),
            AnalyticsEvent.MarketSearched("q", 2) to
                ("market_searched" to mapOf("query_length" to 1, "result_count" to 2)),
            AnalyticsEvent.PortfolioViewed(3) to ("portfolio_viewed" to mapOf("asset_count" to 3)),
            AnalyticsEvent.FeatureToggleOverridden("k", "v") to
                ("feature_toggle_overridden" to mapOf("feature_key" to "k", "new_value" to "v")),
            AnalyticsEvent.AbTestExposure("e", "b") to
                ("ab_test_exposure" to mapOf("experiment_key" to "e", "variant" to "b")),
            AnalyticsEvent.ApiErrorShown(null, null, "s") to ("api_error_shown" to mapOf("screen" to "s")),
            AnalyticsEvent.ApiErrorShown("m", "500", "s") to
                ("api_error_shown" to mapOf("screen" to "s", "message_key" to "m", "http_code" to "500")),
            AnalyticsEvent.AppCrashRecovered("f") to ("app_crash_recovered" to mapOf("feature" to "f")),
            AnalyticsEvent.SlowIntentDetected("vm", 700) to
                ("slow_intent_detected" to mapOf("view_model" to "vm", "duration_ms" to 700L))
        )
        val recorder = Recorder()

        cases.forEach { (event, _) -> recorder.track(event) }

        assertEquals(cases.map { it.second }, recorder.events.map { it.first to it.second })
    }

    @Test
    fun `a composite forwards everything to each tracker`() {
        val a = Recorder()
        val b = Recorder()
        val composite = CompositeAnalyticsTracker(listOf(a, b))

        composite.track(AnalyticsEvent.UserLoggedOut)
        composite.logEvent("raw", null)
        composite.setUserProperty("plan", "pro")
        composite.setUserId("7")

        listOf(a, b).forEach {
            assertEquals(listOf("user_logged_out", "raw"), it.events.map { event -> event.first })
            assertEquals(listOf("plan=pro", "id=7"), it.properties)
        }
    }

    @Test
    fun `the bridge reports errors by type and never the exception message`() {
        val recorder = Recorder()
        val bridge = TrackerBackedAnalyticsBridge(recorder)

        bridge.logEvent("opened", mapOf("n" to 1))
        bridge.logError("failed", IllegalStateException("secret"))

        assertEquals("opened" to mapOf<String, Any>("n" to 1), recorder.events[0])
        assertEquals(
            "app_error" to mapOf<String, Any>("message" to "failed", "exception" to "IllegalStateException"),
            recorder.events[1]
        )
    }
}
