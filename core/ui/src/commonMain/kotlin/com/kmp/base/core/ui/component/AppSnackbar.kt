package com.kmp.base.core.ui.component

import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.kmp.base.core.ui.theme.AppTheme

/**
 * Design-system Snackbar host. Place once in your Scaffold's snackbarHost slot:
 * ```kotlin
 * val snackbarState = rememberAppSnackbarState()
 * Scaffold(snackbarHost = { AppSnackbarHost(snackbarState) }) { ... }
 *
 * // Show a message:
 * LaunchedEffect(sideEffect) {
 *     snackbarState.showSnackbar("Upload complete")
 * }
 * ```
 */
@Composable
fun rememberAppSnackbarState(): SnackbarHostState = remember { SnackbarHostState() }

@Composable
fun AppSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
        snackbar = { data -> AppSnackbarItem(data) },
    )
}

@Composable
private fun AppSnackbarItem(data: SnackbarData) {
    val colors = AppTheme.colors
    Snackbar(
        snackbarData = data,
        containerColor = colors.textPrimary,
        contentColor = colors.backgroundPrimary,
        actionColor = colors.primary,
    )
}

/** Convenience extension — shows a snackbar with an optional action label and returns the result. */
suspend fun SnackbarHostState.showAppSnackbar(
    message: String,
    actionLabel: String? = null,
    duration: SnackbarDuration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
): SnackbarResult = showSnackbar(message = message, actionLabel = actionLabel, duration = duration)
