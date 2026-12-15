package com.kmp.base.ui.common

import com.kmp.base.core.error.model.ErrorSeverity
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.action_cancel
import com.kmp.base.core.ui.action_logout
import com.kmp.base.core.ui.action_ok
import com.kmp.base.core.ui.action_open_app
import com.kmp.base.core.ui.action_open_web
import com.kmp.base.core.ui.action_retry
import com.kmp.base.core.ui.dialog_error_title
import com.kmp.base.core.ui.i18n.localizedMessage
import org.jetbrains.compose.resources.stringResource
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
    onRetry: (() -> Unit)? = null,
    onLogout: () -> Unit = {}
) {
    // 🚩 BUG FIX: Use LaunchedEffect to handle side effects of error state changes
    // But for AlertDialog, we can keep it simple as long as onDismiss resets the state.
    if (error == null) return

    val uriHandler = LocalUriHandler.current

    val message = localizedMessage(error.messageKey)

    AlertDialog(
        onDismissRequest = onDismiss,
        // Low severity is informational (e.g. a toast-like notice), so no "Error" heading.
        title = errorTitle(error),
        text = { Text(message) },
        confirmButton = {
            // Without a retry handler the button would do nothing, so plain OK is shown instead.
            val action = if (error.action == ErrorAction.RETRY && onRetry == null) ErrorAction.NONE else error.action
            when (action) {
                ErrorAction.RETRY -> {
                    TextButton(onClick = {
                        onDismiss()
                        onRetry?.invoke()
                    }) {
                        Text(stringResource(Res.string.action_retry))
                    }
                }

                ErrorAction.LOGOUT -> {
                    TextButton(onClick = {
                        onDismiss()
                        onLogout()
                    }) {
                        Text(stringResource(Res.string.action_logout))
                    }
                }

                ErrorAction.DEEP_LINK, ErrorAction.OPEN_WEB -> {
                    TextButton(onClick = {
                        onDismiss()
                        error.actionData?.let { uri ->
                            runCatching { uriHandler.openUri(uri) }
                                .onFailure { AppLogger.e("GlobalErrorHandler", "Nothing can open $uri", it) }
                        }
                    }) {
                        val label = if (error.action == ErrorAction.OPEN_WEB) {
                            Res.string.action_open_web
                        } else {
                            Res.string.action_open_app
                        }
                        Text(stringResource(label))
                    }
                }

                else -> {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(Res.string.action_ok))
                    }
                }
            }
        },
        dismissButton = {
            val hasAction = error.action != ErrorAction.NONE && (error.action != ErrorAction.RETRY || onRetry != null)
            if (hasAction) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.action_cancel))
                }
            }
        }
    )
}

private fun errorTitle(error: ApiError): (@Composable () -> Unit)? {
    if (error.severity == ErrorSeverity.LOW) return null
    return { Text(stringResource(Res.string.dialog_error_title)) }
}
