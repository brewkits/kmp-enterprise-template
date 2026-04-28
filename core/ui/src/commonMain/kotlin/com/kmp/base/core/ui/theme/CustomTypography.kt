package com.kmp.base.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class CustomTypography(
    val h1: TextStyle = TextStyle.Default,
    val h2: TextStyle = TextStyle.Default,
    val h3: TextStyle = TextStyle.Default,
    val body: TextStyle = TextStyle.Default,
    val bodyBold: TextStyle = TextStyle.Default,
    val subheadline: TextStyle = TextStyle.Default,
    val caption: TextStyle = TextStyle.Default,
    val footnote: TextStyle = TextStyle.Default,
    val button: TextStyle = TextStyle.Default,
    val small: TextStyle = TextStyle.Default,
    val smallBold: TextStyle = TextStyle.Default
)

/**
 * Factory method to create typography with a specific color.
 */
fun createCustomTypography(colors: CustomColors): CustomTypography {
    val base = TextStyle(
        color = colors.textPrimary,
        fontWeight = FontWeight.Normal,
        fontFamily = FontFamily.SansSerif
    )

    return CustomTypography(
        h1 = base.copy(
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 40.sp,
            letterSpacing = (-0.5).sp
        ),
        h2 = base.copy(
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 32.sp,
            letterSpacing = (-0.2).sp
        ),
        h3 = base.copy(
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 28.sp
        ),
        body = base.copy(
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.1.sp
        ),
        bodyBold = base.copy(
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 24.sp,
            letterSpacing = 0.1.sp
        ),
        subheadline = base.copy(
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 20.sp,
            color = colors.textSecondary
        ),
        caption = base.copy(
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = colors.textSecondary
        ),
        footnote = base.copy(
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = colors.textTertiary
        ),
        button = base.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 20.sp,
            letterSpacing = 0.5.sp
        ),
        small = base.copy(
            fontSize = 10.sp,
            lineHeight = 12.sp
        ),
        smallBold = base.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 12.sp
        )
    )
}
