package com.kmp.base.core.ui.util

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import kotlin.random.Random

/**
 * Adds a premium, tactile feel to surfaces by drawing a subtle noise/grain texture.
 * As mandated by the senior review guidelines.
 */
fun Modifier.subtleNoise(
    alpha: Float = 0.03f,
    grainSize: Float = 2f
): Modifier =
    this.drawWithCache {
        onDrawWithContent {
            drawContent()

            // Use a fixed seed for deterministic noise or random for "alive" feel
            val random = Random(42)
            val width = size.width
            val height = size.height

            // Draw small noise dots
            // For performance in a prototype, we draw a limited number of points
            // or a repeatable pattern. Here we simulate it with small rectangles.
            for (i in 0 until (width * height / 1000).toInt()) {
                val x = random.nextFloat() * width
                val y = random.nextFloat() * height
                drawRect(
                    color = Color.Black.copy(alpha = alpha),
                    topLeft = androidx.compose.ui.geometry
                        .Offset(x, y),
                    size = androidx.compose.ui.geometry
                        .Size(grainSize, grainSize),
                    style = Fill
                )
            }
        }
    }
