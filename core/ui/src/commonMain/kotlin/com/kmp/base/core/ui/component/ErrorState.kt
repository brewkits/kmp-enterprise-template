package com.kmp.base.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.ui.theme.AppTheme

/**
 * Error state placeholder with optional retry action.
 *
 * Usage:
 * ```kotlin
 * state.error?.let { error ->
 *     ErrorState(
 *         error = error,
 *         onRetry = { viewModel.loadItems() }
 *     )
 * }
 * ```
 */
@Composable
fun ErrorState(
    modifier: Modifier = Modifier,
    title: String = "Something went wrong",
    message: String? = null,
    error: ApiError? = null,
    retryLabel: String = "Try again",
    onRetry: (() -> Unit)? = null,
) {
    val colors = AppTheme.colors

    val isOffline = error?.action == ErrorAction.RETRY
    val icon: ImageVector = if (isOffline) Icons.Outlined.CloudOff else Icons.Outlined.ErrorOutline
    val displayMessage = message ?: error?.messageKey

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = buildString {
                    append("Error: $title.")
                    displayMessage?.let { append(" $it") }
                }
                liveRegion = LiveRegionMode.Polite
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null, // Decorative — described by parent semantics
            modifier = Modifier.size(72.dp),
            tint = colors.utilityNegative.copy(alpha = 0.7f),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = AppTheme.typography.h2,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        if (displayMessage != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = displayMessage,
                style = AppTheme.typography.body,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
        if (onRetry != null) {
            Spacer(Modifier.height(24.dp))
            PrimaryButton(
                title = retryLabel,
                onClicked = onRetry,
                modifier = Modifier.fillMaxWidth(0.6f),
            )
        }
    }
}
