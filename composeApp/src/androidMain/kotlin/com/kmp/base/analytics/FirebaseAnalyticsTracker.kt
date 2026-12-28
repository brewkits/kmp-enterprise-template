package com.kmp.base.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.kmp.base.core.common.analytics.AnalyticsTracker

/** Production analytics. The advertising ID is disabled in the manifest. */
class FirebaseAnalyticsTracker(
    context: Context
) : AnalyticsTracker {
    private val analytics = FirebaseAnalytics.getInstance(context)

    override fun logEvent(
        name: String,
        params: Map<String, Any>?
    ) {
        val bundle = Bundle()
        params?.forEach { (key, value) ->
            when (value) {
                is Int -> bundle.putLong(key, value.toLong())
                is Long -> bundle.putLong(key, value)
                is Double -> bundle.putDouble(key, value)
                is Float -> bundle.putDouble(key, value.toDouble())
                else -> bundle.putString(key, value.toString())
            }
        }
        analytics.logEvent(name, bundle)
    }

    override fun setUserProperty(
        name: String,
        value: String
    ) = analytics.setUserProperty(name, value)

    override fun setUserId(userId: String?) = analytics.setUserId(userId)
}
