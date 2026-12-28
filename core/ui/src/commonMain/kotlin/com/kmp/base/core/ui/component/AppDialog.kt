package com.kmp.base.core.ui.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kmp.base.core.ui.theme.AppTheme

/**
 * Standard confirmation dialog following the app design system.
 *
 * Usage:
 * ```kotlin
 * AppDialog(
 *     title = "Delete item?",
 *     message = "This cannot be undone.",
 *     confirmLabel = "Delete",
 *     onConfirm = { viewModel.deleteItem() },
 *     onDismiss = { showDialog = false }
 * )
 * ```
 */
@Composable
fun AppDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmLabel: String = "Confirm",
    dismissLabel: String = "Cancel",
    onConfirm: (() -> Unit)? = null,
    destructive: Boolean = false,
) {
    val colors = AppTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = {
            Text(
                text = title,
                style = AppTheme.typography.h2,
                color = colors.textPrimary,
            )
        },
        text = {
            Text(
                text = message,
                style = AppTheme.typography.body,
                color = colors.textSecondary,
            )
        },
        confirmButton = {
            if (onConfirm != null) {
                TextButton(onClick = {
                    onConfirm()
                    onDismiss()
                }) {
                    Text(
                        text = confirmLabel,
                        color = if (destructive) colors.utilityNegative else colors.primary,
                        style = AppTheme.typography.button,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = dismissLabel,
                    color = colors.textSecondary,
                    style = AppTheme.typography.button,
                )
            }
        },
        containerColor = colors.backgroundPrimary,
    )
}
