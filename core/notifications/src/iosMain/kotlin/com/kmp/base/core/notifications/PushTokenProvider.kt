package com.kmp.base.core.notifications

import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.UIKit.UIApplication
import platform.UIKit.unregisterForRemoteNotifications

/**
 * iOS implementation of [PushTokenProvider] backed by Apple Push Notification service (APNs).
 *
 * ## Setup (once per project)
 * 1. Enable Push Notifications capability in Xcode → Target → Signing & Capabilities.
 * 2. Register for remote notifications in `AppDelegate.application(_:didFinishLaunchingWithOptions:)`:
 *    ```swift
 *    UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound]) { _, _ in }
 *    UIApplication.shared.registerForRemoteNotifications()
 *    ```
 * 3. Forward the APNs token to Kotlin via [ApnsBridge.onTokenReceived] from
 *    `AppDelegate.application(_:didRegisterForRemoteNotificationsWithDeviceToken:)`.
 * 4. Forward incoming messages via [ApnsBridge.onMessageReceived] from
 *    `AppDelegate.application(_:didReceiveRemoteNotification:)`.
 *
 * [getToken] returns the last token stored by [ApnsBridge.onTokenReceived].
 */
actual class PushTokenProvider actual constructor() {
    actual suspend fun getToken(): String? {
        val token = ApnsBridge.lastToken
        if (token == null) {
            AppLogger.w(TAG, "APNs token not yet received — call registerForRemoteNotifications first.")
        }
        return token
    }

    /**
     * Stops remote notifications on this device, also those sent through Firebase, which travel
     * over APNs. The app registers again after the next sign-in.
     */
    actual suspend fun deleteToken() {
        ApnsBridge.lastToken = null
        withContext(Dispatchers.Main) { UIApplication.sharedApplication.unregisterForRemoteNotifications() }
        AppLogger.d(TAG, "Unregistered from remote notifications")
    }

    private companion object {
        private const val TAG = "PushTokenProvider"
    }
}

/**
 * Swift–Kotlin bridge for APNs events.
 *
 * Call the `on*` functions from your Swift `AppDelegate` to route APNs
 * events into the Kotlin notification pipeline.
 *
 * Exposed to Swift via SKIE as regular functions (no `@ObjCName` needed).
 */
object ApnsBridge {
    /** The most recently received APNs device token, or `null` if not yet registered. */
    var lastToken: String? = null
        internal set

    private var handler: PushNotificationHandler? = null

    /** Register the handler that receives normalised [PushPayload] events. */
    fun setHandler(handler: PushNotificationHandler) {
        this.handler = handler
    }

    /** Call from `AppDelegate.application(_:didRegisterForRemoteNotificationsWithDeviceToken:)`. */
    fun onTokenReceived(hexToken: String) {
        lastToken = hexToken
        AppLogger.d("ApnsBridge", "APNs token received")
    }

    /**
     * Call from `AppDelegate.application(_:didReceiveRemoteNotification:fetchCompletionHandler:)`.
     * [userInfo] should be the raw notification dictionary as a Map<String, String>.
     */
    fun onMessageReceived(
        title: String,
        body: String,
        data: Map<String, String>,
        isForeground: Boolean
    ) {
        val payload = PushPayload(title = title, body = body, data = data)
        if (isForeground) {
            handler?.onForegroundMessage(payload)
        } else {
            handler?.onNotificationTapped(payload)
        }
    }
}
