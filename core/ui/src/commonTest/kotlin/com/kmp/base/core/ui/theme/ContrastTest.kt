package com.kmp.base.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** WCAG 2.2 AA, 1.4.3: normal text needs 4.5:1 with what is behind it, in every brand and theme. */
class ContrastTest {
    private fun contrast(
        text: Color,
        background: Color,
    ): Float {
        val a = text.compositeOver(background).luminance()
        val b = background.luminance()
        return (max(a, b) + 0.05f) / (min(a, b) + 0.05f)
    }

    private fun CustomColors.pairs(brand: Brand): List<Triple<String, Color, Color>> {
        val pages = listOf("page" to backgroundPrimary, "card" to backgroundSecondary)
        val texts = listOf(
            "textPrimary" to textPrimary,
            "textSecondary" to textSecondary,
            "textTertiary" to textTertiary,
            "primary" to primary,
            "link" to utilityLink,
            "positive" to utilityPositive,
            "negative" to utilityNegative,
            "warning" to utilityWarning,
        )
        val onPages = pages.flatMap { (page, behind) -> texts.map { (n, c) -> Triple("$n on $page", c, behind) } }
        return onPages + listOf(
            Triple("text on primary", textColorOnPrimary, primary),
            Triple("text on negative", textColorOnPrimary, severityNegative),
            Triple("button text", textOnDark, buttonPrimary),
            // The quietest text on the wallet and portfolio cards, over both ends of the gradient.
            Triple("hero start", Color.White.copy(alpha = 0.92f), brand.primary),
            Triple("hero end", Color.White.copy(alpha = 0.92f), brand.secondary),
        )
    }

    @Test
    fun textIsReadableInEveryBrandAndTheme() {
        val tooFaint = Brands.all.flatMap { brand ->
            val light = LightCustomColors.branded(brand)
            val dark = DarkCustomColors.branded(brand, darkTheme = true)
            listOf("light" to light, "dark" to dark)
                .flatMap { (theme, colors) ->
                    colors.pairs(brand).mapNotNull { (what, text, behind) ->
                        val ratio = contrast(text, behind)
                        "${brand.id}/$theme $what: $ratio".takeIf { ratio < 4.5f }
                    }
                }
        }
        assertEquals(emptyList(), tooFaint)
    }

    @Test
    fun materialButtonsAreReadableToo() {
        assertTrue(contrast(LightColorScheme.onPrimary, LightColorScheme.primary) >= 4.5f)
        assertTrue(contrast(DarkColorScheme.onPrimary, DarkColorScheme.primary) >= 4.5f)
    }

    /** The check must bite: these two were in the palette until it was written. */
    @Test
    fun theOldColoursWouldFail() {
        assertTrue(contrast(Color(0xFF94A3B8), Color(0xFFF8FAFC)) < 4.5f)
        assertTrue(contrast(Color(0xFF263445), Color(0xFF6366F1)) < 4.5f)
    }
}
