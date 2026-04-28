package com.kmp.base.core.notifications

/**
 * Platform-agnostic representation of an incoming push notification payload.
 *
 * Both [FcmService] (Android) and [ApnsBridge] (iOS) normalise their
 * platform-specific message formats into this common structure before
 * dispatching to [PushNotificationHandler].
 */
data class PushPayload(
    /** Notification title displayed in the system tray / notification center. */
    val title: String,
    /** Notification body text. */
    val body: String,
    /**
     * Arbitrary key–value data sent from the server (e.g. `conversationId`, `type`).
     * Used by [PushNotificationHandler] to route deep links or trigger data sync.
     */
    val data: Map<String, String> = emptyMap()
)
