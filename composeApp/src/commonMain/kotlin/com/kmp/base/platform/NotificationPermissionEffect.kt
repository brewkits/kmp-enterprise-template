package com.kmp.base.platform

import androidx.compose.runtime.Composable

/**
 * Asks for permission to show notifications if the user has not been asked yet, then calls
 * [onResult] whatever the answer: a push token is useful for silent messages either way.
 *
 * Where the system would show its prompt, [rationale] is drawn first and says why. The system
 * asks only once or twice in the life of an install, so its prompt appears only after a yes
 * there. [mayAsk] false skips both and goes straight to [onResult].
 */
@Composable
expect fun NotificationPermissionEffect(
    mayAsk: Boolean,
    rationale: @Composable (answer: (Boolean) -> Unit) -> Unit,
    onResult: () -> Unit,
)
