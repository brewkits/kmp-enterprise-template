package com.kmp.base.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import platform.UIKit.UIApplication
import platform.UIKit.registerForRemoteNotifications
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

@Composable
actual fun NotificationPermissionEffect(
    mayAsk: Boolean,
    rationale: @Composable (answer: (Boolean) -> Unit) -> Unit,
    onResult: () -> Unit,
) {
    val currentOnResult = rememberUpdatedState(onResult)
    var asking by remember { mutableStateOf(false) }

    fun finish() =
        dispatch_async(dispatch_get_main_queue()) {
            // The APNs token arrives in AppDelegate, which forwards it through onPushToken().
            UIApplication.sharedApplication.registerForRemoteNotifications()
            currentOnResult.value()
        }
    LaunchedEffect(Unit) {
        UNUserNotificationCenter.currentNotificationCenter().getNotificationSettingsWithCompletionHandler { settings ->
            val undecided = settings?.authorizationStatus == UNAuthorizationStatusNotDetermined
            if (undecided && mayAsk) dispatch_async(dispatch_get_main_queue()) { asking = true } else finish()
        }
    }
    if (asking) {
        rationale { accepted ->
            asking = false
            if (accepted) requestAuthorization(::finish) else finish()
        }
    }
}

private fun requestAuthorization(onAnswer: () -> Unit) {
    val options = UNAuthorizationOptionAlert or UNAuthorizationOptionBadge or UNAuthorizationOptionSound
    UNUserNotificationCenter
        .currentNotificationCenter()
        .requestAuthorizationWithOptions(options) { _, _ -> onAnswer() }
}
