package com.kmp.base.core.common.update

/**
 * Platform-agnostic contract for in-app update checking.
 *
 * Android implementation uses Play Core In-App Update API.
 * iOS implementation uses StoreKit / App Store version comparison.
 */
interface InAppUpdateManager {
    /** Check if a newer app version is available for download. */
    suspend fun checkForUpdate(): UpdateAvailability

    /**
     * Trigger the platform update flow.
     * Android: launches Play In-App Update bottom sheet (flexible or immediate).
     * iOS: opens the App Store page for the current app.
     */
    suspend fun startUpdate()
}

sealed class UpdateAvailability {
    /** No update available or update check not supported on this platform. */
    data object UpToDate : UpdateAvailability()

    /** A flexible update is available (download in background). */
    data class FlexibleUpdateAvailable(
        val versionCode: Int,
        val versionName: String
    ) : UpdateAvailability()

    /** An immediate update is required (blocking — critical security patch). */
    data class ImmediateUpdateRequired(
        val versionCode: Int,
        val versionName: String
    ) : UpdateAvailability()

    /** Update check failed (network error, Play Services unavailable, etc.). */
    data class CheckFailed(
        val cause: Throwable
    ) : UpdateAvailability()
}
