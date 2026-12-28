package com.kmp.base.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * Design-system pull-to-refresh container.
 *
 * Wraps the Material 3 [PullToRefreshBox] with consistent semantics.
 * The [onRefresh] lambda runs when the user pulls down past the threshold.
 *
 * @param isRefreshing True while a refresh operation is in progress (shows spinner).
 * @param onRefresh Called when user triggers the pull gesture.
 * @param content The scrollable content that the user pulls down.
 *
 * Usage:
 * ```kotlin
 * AppPullToRefresh(isRefreshing = state.isLoading, onRefresh = viewModel::refresh) {
 *     LazyColumn { ... }
 * }
 * ```
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pullState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = if (isRefreshing) "Refreshing" else "Pull down to refresh"
            },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}
