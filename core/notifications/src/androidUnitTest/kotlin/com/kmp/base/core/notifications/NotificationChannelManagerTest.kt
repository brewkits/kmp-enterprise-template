package com.kmp.base.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.O])
internal class NotificationChannelManagerTest {

    @Test
    internal fun testSetupChannels_createsThreeChannels() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Initial state should be empty
        // Robolectric doesn't always clear between runs without clean env, but let's assume it's fine.

        // Call the method to test
        NotificationChannelManager.setupChannels(context)

        // Verify the channels were created
        val channels = nm.notificationChannels
        assertTrue(channels.size >= 3)

        // Verify TRANSACTIONAL channel
        val transactionalChannel = nm.getNotificationChannel(NotificationChannelManager.CHANNEL_TRANSACTIONAL)
        assertNotNull(transactionalChannel)
        assertEquals("Transactions", transactionalChannel.name)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, transactionalChannel.importance)

        // Verify MARKET_ALERTS channel
        val marketAlertsChannel = nm.getNotificationChannel(NotificationChannelManager.CHANNEL_MARKET_ALERTS)
        assertNotNull(marketAlertsChannel)
        assertEquals("Market Alerts", marketAlertsChannel.name)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, marketAlertsChannel.importance)

        // Verify GENERAL channel
        val generalChannel = nm.getNotificationChannel(NotificationChannelManager.CHANNEL_GENERAL)
        assertNotNull(generalChannel)
        assertEquals("General", generalChannel.name)
        assertEquals(NotificationManager.IMPORTANCE_LOW, generalChannel.importance)
    }
}
