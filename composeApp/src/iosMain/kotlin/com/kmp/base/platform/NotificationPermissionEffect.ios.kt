package com.kmp.base.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import platform.UIKit.UIApplication
import platform.UIKit.registerForRemoteNotifications
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

@Composable
actual fun NotificationPermissionEffect(onResult: () -> Unit) {
    val currentOnResult = rememberUpdatedState(onResult)
    LaunchedEffect(Unit) {
        val options = UNAuthorizationOptionAlert or UNAuthorizationOptionBadge or UNAuthorizationOptionSound
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(options) { _, _ ->
            dispatch_async(dispatch_get_main_queue()) {
                // The APNs token arrives in AppDelegate, which forwards it through onApnsToken().
                UIApplication.sharedApplication.registerForRemoteNotifications()
                currentOnResult.value()
            }
        }
    }
}
