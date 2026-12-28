package com.kmp.base.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.kmp.base.core.common.notification.PushPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * A notification's tap action must open this app and nothing else: an implicit intent inside a
 * PendingIntent can be claimed by any app that declares a matching filter.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SystemTrayPushHandlerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val notifications = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val payload =
        PushPayload(id = "m1", title = "Transfer received", body = "From Ava", deepLink = "kmpbase://wallet")

    @Test
    fun theTapActionIsBoundToThisApp() {
        val launcher = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(context.packageName, "${context.packageName}.MainActivity")
        shadowOf(context.packageManager).addResolveInfoForIntent(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
            android.content.pm.ResolveInfo().apply {
                activityInfo = android.content.pm.ActivityInfo().apply {
                    packageName = context.packageName
                    name = launcher.component!!.className
                }
            },
        )

        assertTrue(SystemTrayPushHandler(context).handle(payload))

        val posted = shadowOf(notifications).allNotifications.single()
        val tap = shadowOf(posted.contentIntent).savedIntent
        assertEquals(context.packageName, tap.`package`)
        assertEquals("kmpbase://wallet", tap.getStringExtra("deepLink"))
    }

    @Test
    fun withoutALauncherActivityTheNotificationHasNoTapActionRatherThanAnImplicitOne() {
        assertTrue(SystemTrayPushHandler(context).handle(payload))

        val posted = shadowOf(notifications).allNotifications.single()
        assertNull(posted.contentIntent)
    }
}
