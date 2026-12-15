package com.kmp.base.platform

import androidx.compose.runtime.Composable

/**
 * Asks for permission to show notifications if the user has not been asked yet, then calls
 * [onResult] whatever the answer: a push token is useful for silent messages either way.
 */
@Composable
expect fun NotificationPermissionEffect(onResult: () -> Unit)
