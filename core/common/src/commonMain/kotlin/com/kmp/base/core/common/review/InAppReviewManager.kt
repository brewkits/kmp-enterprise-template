package com.kmp.base.core.common.review

/**
 * Platform-agnostic contract for in-app review prompts.
 *
 * Android: Google Play In-App Review API
 * iOS: StoreKit SKStoreReviewController.requestReview()
 *
 * Call [requestReview] after a positive user action (e.g., completed a trade,
 * finished onboarding, opened the app 5+ times). The platform decides whether
 * to actually show the dialog — do NOT call this on every launch.
 */
interface InAppReviewManager {
    /**
     * Request the platform to show its review dialog.
     * Returns true if the request was submitted successfully (not necessarily shown).
     */
    suspend fun requestReview(): Boolean
}
