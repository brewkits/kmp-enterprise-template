package com.kmp.base.core.miniapp.api

import com.kmp.base.core.common.analytics.AnalyticsEvent
import kotlinx.coroutines.flow.Flow

/**
 * A secure bridge that allows Mini-Apps to request services from the Host App.
 *
 * This prevents Mini-Apps from directly accessing sensitive Host App components
 * (like DB, Secure Storage, or specific Repositories).
 */
interface MiniAppBridge {
    /**
     * Navigates the Host App to a specific deep link.
     */
    fun navigateTo(deepLink: String)

    /**
     * Logs an analytics event via the Host App's infrastructure.
     */
    fun trackEvent(event: AnalyticsEvent)

    /**
     * Requests a Host App permission (e.g. Camera, Location).
     */
    suspend fun requestPermission(permission: String): Boolean

    /**
     * Returns a Flow of secure user preferences allowed for Mini-Apps (e.g. Currency, Theme).
     */
    fun getPublicPreferences(): Flow<Map<String, String>>
}
