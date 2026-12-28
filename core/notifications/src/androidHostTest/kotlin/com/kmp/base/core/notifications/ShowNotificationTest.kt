package com.kmp.base.core.notifications

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class ShowNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = shadowOf(context.getSystemService(NotificationManager::class.java))

    @Before
    fun setUp() = NotificationChannelManager.setupChannels(context)

    private fun show(
        channel: String,
        bigText: String? = null
    ): Notification {
        NotificationChannelManager.showNotification(context, 7, channel, "Transfer sent", "$25.00 to Ava", bigText)
        return manager.getNotification(7)
    }

    @Test
    fun `a secure lock screen shows that something arrived, not what`() {
        val shown = show(NotificationChannelManager.CHANNEL_TRANSACTIONAL)

        assertEquals(Notification.VISIBILITY_PRIVATE, shown.visibility)
        assertEquals("$25.00 to Ava", shown.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        val public = shown.publicVersion
        assertNull(public.extras.getCharSequence(Notification.EXTRA_TEXT))
        assertEquals(
            false,
            public.extras
                .getCharSequence(Notification.EXTRA_TITLE)
                .toString()
                .contains("Transfer")
        )
    }

    @Test
    fun `every channel shows its notification, long texts in full`() {
        val channels = listOf(
            NotificationChannelManager.CHANNEL_TRANSACTIONAL,
            NotificationChannelManager.CHANNEL_MARKET_ALERTS,
            NotificationChannelManager.CHANNEL_GENERAL,
        )
        channels.forEach { channel ->
            val shown = show(channel, bigText = "The long version")
            assertEquals(channel, shown.channelId)
            assertEquals("The long version", shown.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString())
        }
    }
}
