package com.kmp.base.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.theme.BrewKitsPrimary
import com.kmp.base.core.ui.theme.BrewKitsAccent

/**
 * Procedural Logo for the BrewKits ecosystem.
 * Represents precision, crafting (brewing), and technological kits.
 */
@Composable
fun BrewKitsLogo(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    primaryColor: Color = BrewKitsPrimary,
    accentColor: Color = BrewKitsAccent
) {
    Canvas(modifier = modifier.size(size)) {
        val width = size.toPx()
        val height = size.toPx()

        // 1. Draw the "Kit" Base (Rounded Square)
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(primaryColor, primaryColor.copy(alpha = 0.8f)),
                start = Offset.Zero,
                end = Offset(width, height)
            ),
            size = Size(width, height),
            cornerRadius = CornerRadius(width * 0.25f)
        )

        // 2. Draw the "Brewing" Drop / stylized 'b'
        val path = Path().apply {
            moveTo(width * 0.35f, height * 0.25f)
            lineTo(width * 0.35f, height * 0.75f)
            cubicTo(
                width * 0.35f,
                height * 0.85f,
                width * 0.65f,
                height * 0.85f,
                width * 0.65f,
                height * 0.70f
            )
            cubicTo(
                width * 0.65f,
                height * 0.55f,
                width * 0.35f,
                height * 0.55f,
                width * 0.35f,
                height * 0.55f
            )
        }

        drawPath(
            path = path,
            color = Color.White,
            style = Stroke(width = width * 0.08f)
        )

        // 3. Draw the "Digital Essence" (Accent Dot)
        drawCircle(
            color = accentColor,
            radius = width * 0.12f,
            center = Offset(width * 0.75f, height * 0.25f)
        )

        // 4. Subtle inner glow
        drawCircle(
            color = Color.White.copy(alpha = 0.3f),
            radius = width * 0.05f,
            center = Offset(width * 0.75f, height * 0.25f)
        )
    }
}
