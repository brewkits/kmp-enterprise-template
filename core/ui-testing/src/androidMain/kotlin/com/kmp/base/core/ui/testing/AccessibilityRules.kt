package com.kmp.base.core.ui.testing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.kmp.base.core.ui.theme.AppTheme

/** The largest font size Android offers in its settings, and what WCAG 1.4.4 asks for. */
const val LARGEST_FONT: Float = 2f

/** Shows [content] in the app's theme as a user with the font size [fontScale] sees it. */
fun ComposeContentTestRule.setScreen(
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
): Unit =
    setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            AppTheme { content() }
        }
    }

/**
 * One line per problem; empty when the screen passes. Checked:
 * - every clickable element has something a screen reader can announce: text or a content
 *   description (WCAG 1.1.1, 4.1.2), on the merged tree, which is what TalkBack reads;
 * - no text is cut off or broken inside a word (WCAG 1.4.4, with [setScreen] at [LARGEST_FONT]). Needs real font
 *   metrics: `@GraphicsMode(GraphicsMode.Mode.NATIVE)` on the test.
 *
 * Not covered here: touch target size (Compose widens the pointer area of any element smaller
 * than 48 dp by itself) and colour contrast (ContrastTest in :core:ui checks the palette).
 */
fun ComposeContentTestRule.accessibilityViolations(): List<String> = unlabelledControls() + cutOffTexts()

private fun ComposeContentTestRule.unlabelledControls(): List<String> =
    // Every window counts: a bottom sheet or dialog is a root of its own.
    onAllNodes(isRoot())
        .fetchSemanticsNodes()
        .flatMap { it.flatten() }
        .filter { it.config.getOrNull(SemanticsActions.OnClick) != null && it.label().isBlank() }
        .map { "clickable node ${it.id} at ${it.boundsInRoot} has no label for screen readers" }

private fun SemanticsNode.label(): String {
    val text = config.getOrNull(SemanticsProperties.Text).orEmpty()
    val description = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    return text.joinToString("") + description.joinToString("")
}

private fun ComposeContentTestRule.cutOffTexts(): List<String> =
    onAllNodes(isRoot(), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { it.flatten() }
        .mapNotNull { it.textLayout() }
        .mapNotNull { layout ->
            when {
                layout.isCutOff() -> "text is cut off: \"${layout.layoutInput.text}\""
                layout.breaksAWord() -> "text is broken inside a word: \"${layout.layoutInput.text}\""
                else -> null
            }
        }

/** By hand, not `hasVisualOverflow`: that one counts a fraction of a pixel lost in rounding. */
private fun TextLayoutResult.isCutOff(): Boolean {
    val lines = 0 until lineCount
    val tooTall = multiParagraph.height > size.height + 1
    val tooWide = lines.any { getLineRight(it) - getLineLeft(it) > size.width + 1 }
    return tooTall || tooWide || multiParagraph.didExceedMaxLines || lines.any(::isLineEllipsized)
}

/** "Portfo-lio": the text is all there, but its box is too narrow for one of its words. */
private fun TextLayoutResult.breaksAWord(): Boolean {
    val text = layoutInput.text
    return (0 until lineCount - 1).map { getLineEnd(it) }.any { end ->
        end in 1..text.lastIndex && text[end - 1].isLetter() && text[end].isLetter()
    }
}

private fun SemanticsNode.textLayout(): TextLayoutResult? {
    val results = mutableListOf<TextLayoutResult>()
    config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
    return results.firstOrNull()
}

private fun SemanticsNode.flatten(): List<SemanticsNode> = listOf(this) + children.flatMap { it.flatten() }
