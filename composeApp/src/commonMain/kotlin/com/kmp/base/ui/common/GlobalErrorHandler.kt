package com.kmp.base.ui.common

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction

@Composable
fun GlobalErrorHandler(
    error: ApiError?,
    onDismiss: () -> Unit,
    onRetry: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    // 🚩 BUG FIX: Use LaunchedEffect to handle side effects of error state changes
    // But for AlertDialog, we can keep it simple as long as onDismiss resets the state.
    if (error == null) return

    val uriHandler = LocalUriHandler.current

    // Real localization: Map messageKey to actual user-friendly strings.
    // If you don't have a sophisticated ResourceMapper, at least fallback gracefully.
    val message = error.messageKey ?: "An unexpected error occurred"

    val title = "Error" // Should also use stringResource(Res.string.error_title)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            when (error.action) {
                ErrorAction.RETRY -> {
                    TextButton(onClick = {
                        onDismiss()
                        onRetry()
                    }) {
                        Text("Retry") // Should be stringResource(Res.string.retry)
                    }
                }

                ErrorAction.LOGOUT -> {
                    TextButton(onClick = {
                        onDismiss()
                        onLogout()
                    }) {
                        Text("Logout") // Should be stringResource(Res.string.logout)
                    }
                }

                ErrorAction.DEEP_LINK, ErrorAction.OPEN_WEB -> {
                    TextButton(onClick = {
                        onDismiss()
                        error.actionData?.let { uriHandler.openUri(it) }
                    }) {
                        Text(if (error.action == ErrorAction.OPEN_WEB) "Open Web" else "Open App")
                    }
                }

                else -> {
                    TextButton(onClick = onDismiss) {
                        Text("OK")
                    }
                }
            }
        },
        dismissButton = {
            if (error.action != ErrorAction.NONE) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
