package com.kmp.base.core.ui.mvi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.common.mvi.UiAction
import kotlinx.coroutines.flow.Flow

/**
 * Collects a one-shot effect stream for as long as the caller stays in composition.
 *
 * Deliberately not tied to the STARTED lifecycle state: effect streams have no replay, so
 * anything emitted while collection is paused would be lost.
 */
@Composable
fun <T> Flow<T>.collectAsEffect(onEffect: suspend (T) -> Unit) {
    val currentOnEffect by rememberUpdatedState(onEffect)
    LaunchedEffect(this) {
        collect { currentOnEffect(it) }
    }
}

/** Executes a [UiAction]. The app root provides the real implementation. */
val LocalUiActionHandler = staticCompositionLocalOf<(UiAction) -> Unit> { {} }

/** Forwards the actions a ViewModel dispatches to [LocalUiActionHandler]. Call once per screen. */
@Composable
fun CollectUiActions(viewModel: BaseMviViewModel<*, *>) {
    val handler = LocalUiActionHandler.current
    viewModel.uiRelay.collectAsEffect { handler(it) }
}
