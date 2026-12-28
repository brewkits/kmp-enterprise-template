package com.kmp.base.core.ui.testing

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Runs every test of a subclass at the normal and at the largest font size. The screen is as
 * narrow as a small phone, and tall so that lazy lists show every row.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w360dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenAccessibilityTest(
    protected val fontScale: Float,
) {
    @get:Rule
    val compose = createComposeRule()

    /** Shows [content], waits until [loadedText] is on it, and fails with every problem found. */
    protected fun assertAccessible(
        loadedText: String,
        content: @Composable () -> Unit,
    ) {
        compose.setScreen(fontScale, content)
        waitFor(loadedText)
        assertAccessible()
    }

    protected fun assertAccessible() {
        compose.waitForIdle()
        assertEquals(emptyList<String>(), compose.accessibilityViolations())
    }

    protected fun waitFor(text: String) =
        compose.waitUntil(timeoutMillis = 10_000) {
            val matcher = hasText(text, substring = true) or hasContentDescription(text, substring = true)
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "font x{0}")
        fun fontScales(): List<Float> = listOf(1f, LARGEST_FONT)
    }
}
