package com.kmp.base.core.common.privacy

import com.kmp.base.core.common.analytics.AnalyticsTracker
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConsentGatedAnalyticsTrackerTest {
    private class Recorder : AnalyticsTracker {
        val calls = mutableListOf<String>()

        override fun logEvent(
            name: String,
            params: Map<String, Any>?,
        ) {
            calls += "event:$name"
        }

        override fun setUserProperty(
            name: String,
            value: String,
        ) {
            calls += "property:$name"
        }

        override fun setUserId(userId: String?) {
            calls += "user:$userId"
        }
    }

    @Test
    fun nothingLeavesWithoutConsent() {
        val recorder = Recorder()
        val tracker = ConsentGatedAnalyticsTracker(recorder, InMemoryPrivacyConsent())

        tracker.logEvent("screen_view", mapOf("screen" to "wallet"))
        tracker.setUserProperty("plan", "plus")
        tracker.setUserId("u1")

        assertTrue(recorder.calls.isEmpty())
    }

    @Test
    fun withConsentEverythingIsForwardedAndRevokingStopsIt() =
        runTest {
            val recorder = Recorder()
            val consent = InMemoryPrivacyConsent()
            val tracker = ConsentGatedAnalyticsTracker(recorder, consent)

            consent.update(ConsentChoices(analytics = true))
            tracker.setUserId("u1")
            tracker.logEvent("send_money")
            consent.update(ConsentChoices(analytics = false))
            tracker.logEvent("after_revoke")
            tracker.setUserId(null)

            assertEquals(listOf("user:u1", "event:send_money", "user:null"), recorder.calls)
        }

    @Test
    fun crashReportConsentAloneDoesNotAllowAnalytics() =
        runTest {
            val recorder = Recorder()
            val consent = InMemoryPrivacyConsent(ConsentChoices(crashReports = true))
            ConsentGatedAnalyticsTracker(recorder, consent).logEvent("screen_view")

            assertTrue(recorder.calls.isEmpty())
        }
}
