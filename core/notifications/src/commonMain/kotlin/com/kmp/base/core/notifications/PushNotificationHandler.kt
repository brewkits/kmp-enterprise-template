package com.kmp.base.core.notifications

/**
 * Handles incoming push notification payloads after platform normalisation.
 *
 * Implement this interface in the app layer (`:composeApp`) or in a feature
 * module (e.g. `:feature:chat`) to react to notification events:
 * - Display an in-app banner
 * - Navigate to a specific screen via DeepLinkRouter
 * - Trigger a background data sync via SyncWorker
 *
 * Register the implementation in Koin and inject it into [FcmService] /
 * [ApnsBridge] to receive payloads.
 */
interface PushNotificationHandler {
    /**
     * Called when a push notification is received while the app is in the foreground.
     * Use this to show an in-app snackbar or update local state without navigating.
     */
    fun onForegroundMessage(payload: PushPayload)

    /**
     * Called when the user taps a notification that was shown in the system tray
     * (app was in background or killed). Use this to navigate to the relevant screen.
     */
    fun onNotificationTapped(payload: PushPayload)
}

/**
 * Provides the device-specific push token to the server for subscription.
 *
 * Platform actuals:
 * - Android: retrieves the FCM registration token
 * - iOS: retrieves the APNs device token
 *
 * Call [getToken] after the user grants notification permission and send
 * the result to your backend's device-registration endpoint.
 */
expect class PushTokenProvider() {
    /**
     * Returns the current push token, or `null` if notifications are not
     * available / the token has not been generated yet.
     */
    suspend fun getToken(): String?

    /**
     * Deletes the local token registration. Call this on logout so the server
     * stops delivering notifications to this device.
     */
    suspend fun deleteToken()
}
