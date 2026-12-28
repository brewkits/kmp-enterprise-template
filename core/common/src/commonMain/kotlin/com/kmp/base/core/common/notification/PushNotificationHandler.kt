package com.kmp.base.core.common.notification

/**
 * Cross-platform contract for handling incoming push notifications.
 *
 * Implement this interface in each feature module to react to notifications
 * directed at that feature (e.g., ChatNotificationHandler, OrderNotificationHandler).
 *
 * Platform integration:
 * - **Android**: Register [PushNotificationHandler] in a FirebaseMessagingService subclass.
 *   See `androidMain/notification/FcmService.kt` for the wiring point.
 * - **iOS**: Call [handle] from AppDelegate's `application(_:didReceiveRemoteNotification:)`.
 *   See `iosMain/notification/ApnsBridge.kt`.
 *
 * Setup checklist:
 * 1. Add `google-services.json` (Android) and APNs certificate (iOS) to the project.
 * 2. Add Firebase Messaging dependency: `implementation(libs.firebase.messaging)`.
 * 3. Implement `FcmService` and declare it in `AndroidManifest.xml`.
 * 4. Request notification permission at runtime (use [PermissionManager.requestPermission]).
 * 5. Register [PushNotificationHandler] implementations in your Koin DI module.
 */
interface PushNotificationHandler {
    /**
     * Handle an incoming push notification payload.
     * Return `true` if this handler consumed the notification.
     */
    fun handle(payload: PushPayload): Boolean
}

/**
 * Parsed representation of a push notification.
 *
 * Both FCM (Android) and APNs (iOS) payloads are normalised into this
 * model before being dispatched to [PushNotificationHandler] implementations.
 */
data class PushPayload(
    /** Notification identifier for deduplication (FCM message ID or APNs apns-id). */
    val id: String,
    /** Notification title (from the `notification` block or `aps.alert.title`). */
    val title: String?,
    /** Notification body text. */
    val body: String?,
    /** Deep link URI to open when the user taps the notification. */
    val deepLink: String? = null,
    /** Arbitrary key-value data from the `data` payload block. */
    val data: Map<String, String> = emptyMap(),
    /** Feature type — used to route the payload to the correct handler. */
    val type: PushType = PushType.GENERIC
)

enum class PushType {
    GENERIC, // Informational — show in notification tray
    CHAT_MESSAGE, // New chat message
    ORDER_UPDATE, // Order status change
    FORCE_UPDATE, // App update required
    DEEP_LINK, // Navigate to a specific screen
}
