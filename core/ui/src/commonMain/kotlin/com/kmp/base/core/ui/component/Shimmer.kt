package com.kmp.base.core.ui.component

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent

/**
 * Inspired by MortyComposeKMP: Enterprise-grade shimmer loading effect.
 */
fun Modifier.shimmerLoading(): Modifier =
    composed {
        val shimmerColors = listOf(
            Color.LightGray.copy(alpha = 0.6f),
            Color.LightGray.copy(alpha = 0.2f),
            Color.LightGray.copy(alpha = 0.6f),
        )

        val transition = rememberInfiniteTransition()
        val translateAnimation = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1000f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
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
