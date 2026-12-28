package com.kmp.base.push

import com.kmp.base.core.common.notification.PushNotificationHandler
import com.kmp.base.core.common.notification.PushPayload
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter

/**
 * iOS counterpart of Android's SystemTrayPushHandler, for pushes the app itself must show (a
 * data-only push, or the demo's test push). APNs shows ordinary alert pushes on its own; tapping
 * either kind reaches the app's notification delegate (iOSApp.swift), which hands the payload's
 * "deepLink" to the shared DeepLinkRouter. Nothing is shown while signed out.
 */
class LocalNotificationPushHandler(
    private val isSignedIn: () -> Boolean,
) : PushNotificationHandler {
    override fun handle(payload: PushPayload): Boolean {
        val title = payload.title?.takeIf { isSignedIn() } ?: return false
        val content = UNMutableNotificationContent().apply {
            setTitle(title)
            setBody(payload.body.orEmpty())
            setSound(UNNotificationSound.defaultSound)
            payload.deepLink?.let { setUserInfo(mapOf<Any?, Any?>(DEEP_LINK_KEY to it)) }
        }
        val request = UNNotificationRequest.requestWithIdentifier(payload.id, content, trigger = null)
        // Never asks for permission here: the app explains first (NotificationPermissionEffect).
        // Without permission iOS drops the request.
        UNUserNotificationCenter
            .currentNotificationCenter()
            .addNotificationRequest(request, withCompletionHandler = null)
        return true
    }

    companion object {
        /** The userInfo key iOSApp.swift reads on tap; same name as Android's intent extra. */
        const val DEEP_LINK_KEY = "deepLink"
    }
}
