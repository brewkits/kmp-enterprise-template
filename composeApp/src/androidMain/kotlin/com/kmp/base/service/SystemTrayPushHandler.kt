package com.kmp.base.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.kmp.base.core.common.notification.PushNotificationHandler
import com.kmp.base.core.common.notification.PushPayload
import com.kmp.base.core.common.notification.PushType
import com.kmp.base.core.notifications.NotificationChannelManager

/**
 * Fallback handler: Firebase shows nothing by itself while the app is in the foreground, or for
 * data-only messages. Feature handlers registered before this one can consume a payload first.
 */
class SystemTrayPushHandler(
    private val context: Context,
    /** A push that arrives after sign-out (unregistering the token can fail) is not shown. */
    private val isSignedIn: () -> Boolean = { true },
) : PushNotificationHandler {
    override fun handle(payload: PushPayload): Boolean {
        val title = payload.title?.takeIf { isSignedIn() } ?: return false
        // FCM omits messageId for some sends; the "unknown" fallback gave every such push the
        // same id, so each one replaced the previous notification.
        val id = if (payload.id == UNKNOWN_MESSAGE_ID) {
            (title + payload.body.orEmpty() + payload.deepLink.orEmpty()).hashCode() xor System.nanoTime().toInt()
        } else {
            payload.id.hashCode()
        }
        // The app's launcher activity, resolved at run time: this library cannot name the
        // application module's MainActivity.
        val intent = (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent())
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

private const val UNKNOWN_MESSAGE_ID = "unknown"
