package com.kmp.base.service

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.kmp.base.core.common.notification.PushNotificationDispatcher
import com.kmp.base.core.common.notification.PushPayload
import com.kmp.base.core.common.notification.PushType
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.push.PushRegistrar
import org.koin.android.ext.android.inject

class AppFirebaseMessagingService : FirebaseMessagingService() {
    private val dispatcher: PushNotificationDispatcher by inject()
    private val pushRegistrar: PushRegistrar by inject()

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        AppLogger.d("FCM", "FCM token rotated")
        pushRegistrar.onNewToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        AppLogger.d("FCM", "Received message from: ${message.from}")

        val typeStr = message.data["type"] ?: "GENERIC"
        val type = try {
            PushType.valueOf(typeStr.uppercase())
        } catch (ignored: IllegalArgumentException) {
            AppLogger.w("FCM", "Unknown push type: '$typeStr' — defaulting to GENERIC", ignored)
            PushType.GENERIC
        }

        val payload = PushPayload(
            id = message.messageId ?: "unknown",
            title = message.notification?.title ?: message.data["title"],
            body = message.notification?.body ?: message.data["body"],
            deepLink = message.data["deepLink"],
            data = message.data,
            type = type
        )

        val handled = dispatcher.dispatch(payload)
        if (!handled) {
            AppLogger.w("FCM", "Notification not handled by any handler")
        }
    }
}
