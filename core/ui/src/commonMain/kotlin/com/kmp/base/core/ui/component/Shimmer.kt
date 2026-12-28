package com.kmp.base.core.ui.component

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent

private const val EDGE_ALPHA = 0.6f
private const val CENTER_ALPHA = 0.2f
private const val SWEEP_PX = 1000f
private const val SWEEP_MS = 1000

/**
 * Inspired by MortyComposeKMP: shimmer loading effect.
 */
fun Modifier.shimmerLoading(): Modifier =
    composed {
        val shimmerColors = listOf(
            Color.LightGray.copy(alpha = EDGE_ALPHA),
            Color.LightGray.copy(alpha = CENTER_ALPHA),
            Color.LightGray.copy(alpha = EDGE_ALPHA),
        )

        val transition = rememberInfiniteTransition()
        val translateAnimation = transition.animateFloat(
            initialValue = 0f,
            targetValue = SWEEP_PX,
            animationSpec = infiniteRepeatable(
                animation = tween(SWEEP_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        )

        Modifier.drawWithContent {
            // Draw the actual content (Card, Text, etc.) FIRST
            drawContent()

            // Then draw the shimmer OVER the content with a BlendMode or Alpha
            // so it doesn't completely hide the content beneath it.
            drawRect(
                brush = Brush.linearGradient(
                    colors = shimmerColors,
                    start = Offset.Zero,
                    end = Offset(x = translateAnimation.value, y = translateAnimation.value)
                ),
                blendMode = androidx.compose.ui.graphics.BlendMode.SrcOver
            )
        }
    }
