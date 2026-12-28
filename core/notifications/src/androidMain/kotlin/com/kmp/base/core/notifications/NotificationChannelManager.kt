package com.kmp.base.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.kmp.base.core.logger.AppLogger

/**
 * Sets up Android notification channels and dispatches rich notifications.
 *
 * Call [setupChannels] once at app startup (in Application.onCreate or Koin init).
 * Rich notifications (with actions, big-text, heads-up) are built here
 * and dispatched to the system tray for background payloads.
 *
 * Channels:
 * - TRANSACTIONAL: High priority — trade confirmations, payment receipts (critical alerts)
 * - MARKET_ALERTS: Default priority — price alerts, watchlist hits
 * - GENERAL: Low priority — news, promotions, system messages
 */
object NotificationChannelManager {
    const val CHANNEL_TRANSACTIONAL = "channel_transactional"
    const val CHANNEL_MARKET_ALERTS = "channel_market_alerts"
    const val CHANNEL_GENERAL = "channel_general"

    private const val TAG = "NotificationChannelManager"

    fun setupChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_TRANSACTIONAL,
                "Transactions",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Critical alerts: trade confirmations, payment receipts"
                enableVibration(true)
                enableLights(true)
            },
            NotificationChannel(
                CHANNEL_MARKET_ALERTS,
                "Market Alerts",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Price alerts, watchlist hits, market events"
            },
            NotificationChannel(
                CHANNEL_GENERAL,
                "General",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "News, promotions, and system messages"
            },
        )

        channels.forEach { nm.createNotificationChannel(it) }
        AppLogger.d(TAG, "Notification channels registered: ${channels.map { it.id }}")
    }

    /** Build and show a rich notification in the system tray. */
    @Suppress("LongParameterList")
    @android.annotation.SuppressLint("MissingPermission")
    fun showNotification(
        context: Context,
        id: Int,
        channelId: String,
        title: String,
        body: String,
        bigText: String? = null,
        smallIconRes: Int = android.R.drawable.ic_dialog_info,
        contentIntent: android.app.PendingIntent? = null,
    ) {
        val builder = NotificationCompat
            .Builder(context, channelId)
            .setSmallIcon(smallIconRes)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(
                when (channelId) {
                    CHANNEL_TRANSACTIONAL -> NotificationCompat.PRIORITY_HIGH
                    CHANNEL_MARKET_ALERTS -> NotificationCompat.PRIORITY_DEFAULT
                    else -> NotificationCompat.PRIORITY_LOW
                }
            ).setAutoCancel(true)
            // The content can be account data (orders, balances): on a secure lock screen show
            // only that a notification arrived, with this public version in its place.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat
                    .Builder(context, channelId)
                    .setSmallIcon(smallIconRes)
                    .setContentTitle(context.applicationInfo.loadLabel(context.packageManager))
                    .build()
            ).setContentIntent(contentIntent)

        bigText?.let {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(it))
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        }.onFailure {
            AppLogger.w(TAG, "Failed to show notification id=$id: ${it.message}")
        }
    }
}
