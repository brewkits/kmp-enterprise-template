package com.kmp.base.core.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.a11y_loading
import com.kmp.base.core.ui.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Full-screen loading overlay. Blocks all touch events while visible.
 *
 * Usage:
 * ```kotlin
 * Box {
 *     ScreenContent()
 *     LoadingOverlay(visible = state.isLoading)
 * }
 * ```
 */
@Composable
fun LoadingOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        val colors = AppTheme.colors
        val loadingLabel = stringResource(Res.string.a11y_loading)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.backgroundPrimary.copy(alpha = 0.7f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                // One "Loading" node for screen readers. Without it TalkBack/VoiceOver said
                // nothing and still let the user move through the blocked content underneath.
                .clearAndSetSemantics {
                    contentDescription = loadingLabel
                    liveRegion = LiveRegionMode.Polite
                },
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(48.dp),
                color = colors.primary,
            )
        }
    }
}
