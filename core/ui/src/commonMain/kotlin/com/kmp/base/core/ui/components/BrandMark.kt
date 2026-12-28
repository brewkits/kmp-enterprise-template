package com.kmp.base.core.ui.components

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.theme.Brand

private const val CORNER_FRACTION = 0.28f
private const val LETTER_FRACTION = 0.5f

/**
 * The brand's logo, drawn rather than shipped as an image: a rounded square in the brand's
 * gradient with its monogram. A white-label build gets a matching mark without new assets.
 */
@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    brand: Brand = AppTheme.brand,
) {
    // A logo, not text: it does not grow with the font size and out of its square.
    val letter = with(LocalDensity.current) { (size * LETTER_FRACTION).toSp() }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * CORNER_FRACTION))
            .background(Brush.linearGradient(listOf(brand.primary, brand.secondary)))
            .clearAndSetSemantics { contentDescription = brand.name },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = brand.monogram.toString(),
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = letter,
            lineHeight = letter,
        )
    }
}
