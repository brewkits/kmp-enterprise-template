package com.kmp.base.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.kmp.base.MainActivity
import com.kmp.base.core.common.notification.PushNotificationHandler
import com.kmp.base.core.common.notification.PushPayload
import com.kmp.base.core.common.notification.PushType
import com.kmp.base.core.notifications.NotificationChannelManager

/**
 * Fallback handler: Firebase shows nothing by itself while the app is in the foreground, or for
 * data-only messages. Feature handlers registered before this one can consume a payload first.
 */
class SystemTrayPushHandler(
    private val context: Context
) : PushNotificationHandler {
    override fun handle(payload: PushPayload): Boolean {
        val title = payload.title ?: return false
        val id = payload.id.hashCode()
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("deepLink", payload.deepLink)
        NotificationChannelManager.showNotification(
            context = context,
            id = id,
            channelId = if (payload.type == PushType.ORDER_UPDATE) {
                NotificationChannelManager.CHANNEL_TRANSACTIONAL
            } else {
                NotificationChannelManager.CHANNEL_GENERAL
            },
            title = title,
            body = payload.body.orEmpty(),
            contentIntent = PendingIntent.getActivity(
                context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        return true
    }
}
