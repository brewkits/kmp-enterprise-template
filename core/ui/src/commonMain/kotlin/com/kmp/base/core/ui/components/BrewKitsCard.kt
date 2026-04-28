package com.kmp.base.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.theme.AppTheme

/**
 * Premium Card with multi-layered shadows to create a "lifted" feel.
 */
@Composable
fun BrewKitsCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = AppTheme.colors.backgroundSecondary,
    elevation: Dp = 8.dp,
    cornerRadius: Dp = 24.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            // Layer 1: Ambient Shadow
            .shadow(
                elevation = elevation / 2,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = Color.Black.copy(alpha = 0.1f),
                spotColor = Color.Black.copy(alpha = 0.1f)
            )
            // Layer 2: Spot Shadow (The "Lift")
            .shadow(
                elevation = elevation,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = AppTheme.colors.primary.copy(alpha = 0.1f)
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor)
    ) {
        content()
    }
}
