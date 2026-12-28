package com.kmp.base

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.net.toUri

/**
 * Home-screen shortcuts into the app. Each button is an ordinary deep link, so it goes through
 * the same DeepLinkRouter, auth guard and app lock as a link from anywhere else. It shows no
 * balance: a home or lock screen is visible to anyone holding the phone.
 */
class QuickActionsWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_actions)
        ACTIONS.forEachIndexed { index, (viewId, link) ->
            views.setOnClickPendingIntent(viewId, linkIntent(context, index, link))
        }
        widgetIds.forEach { manager.updateAppWidget(it, views) }
    }

    private fun linkIntent(
        context: Context,
        requestCode: Int,
        link: String,
    ): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, link.toUri())
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        /** Button → deep link. Every link must parse in DeepLinkRouter. */
        val ACTIONS: List<Pair<Int, String>> = listOf(
            R.id.widget_wallet to "kmpbase://wallet",
            R.id.widget_apps to "kmpbase://apps",
            R.id.widget_split to "kmpbase://miniapp/splitbill",
        )
    }
}
