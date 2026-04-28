package com.kmp.base.core.common.notification

import com.kmp.base.core.logger.AppLogger

/**
 * APNs (Apple Push Notification service) integration bridge.
 *
 * TO ACTIVATE:
 * 1. Enable "Push Notifications" capability in Xcode → Signing & Capabilities.
 * 2. Upload your APNs Auth Key (.p8) or certificate to Firebase Console / your backend.
 * 3. Request notification permission at launch (see [requestPermission] below).
 * 4. In `AppDelegate.swift`, forward notification events to this bridge:
 *    ```swift
 *    func application(_ application: UIApplication,
 *                     didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
 *        ApnsBridgeKt.onDeviceTokenReceived(deviceToken.hexString)
 *    }
 *
 *    func application(_ application: UIApplication,
 *                     didReceiveRemoteNotification userInfo: [AnyHashable: Any],
 *                     fetchCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void) {
 *        ApnsBridgeKt.onNotificationReceived(userInfo)
 *        completionHandler(.newData)
 *    }
 *    ```
 *
 * Handling from Kotlin:
 * ```kotlin
 * @Suppress("unused") // called from Swift
 * fun onDeviceTokenReceived(hexToken: String) {
 *     AppLogger.d("ApnsBridge", "Device token: $hexToken")
 *     // Backend integration: Send token to your backend API via a Repository
 * }
 *
 * @Suppress("unused")
 * fun onNotificationReceived(userInfo: Map<Any?, *>) {
 *     val payload = PushPayload(
 *         id       = userInfo["apns-id"] as? String ?: "",
 *         title    = (userInfo["aps"] as? Map<*, *>)?.get("alert")?.let {
 *                        (it as? Map<*, *>)?.get("title") as? String ?: it as? String
 *                    },
 *         body     = (userInfo["aps"] as? Map<*, *>)?.let {
 *                        (it["alert"] as? Map<*, *>)?.get("body") as? String
 *                    },
 *         deepLink = userInfo["deep_link"] as? String,
 *         type     = PushType.fromString(userInfo["type"] as? String)
 *     )
 *     val dispatcher = KoinPlatform.getKoin().get<PushNotificationDispatcher>()
 *     dispatcher.dispatch(payload)
 * }
 * ```
 */
object ApnsBridge {
    fun logSetupRequired() {
        AppLogger.w("ApnsBridge", "APNs not configured — enable Push Notifications capability in Xcode.")
    }
}
