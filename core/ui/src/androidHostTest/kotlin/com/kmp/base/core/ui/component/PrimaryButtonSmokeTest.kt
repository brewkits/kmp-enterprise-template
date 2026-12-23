package com.kmp.base.core.ui.component

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.kmp.base.core.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Smoke tests for [PrimaryButton].
 *
 * Covers the golden-path rendering contract:
 * - Displays and is enabled when idle
 * - Fires onClick exactly once per tap
 * - Throttles double-taps within 500 ms
 * - Disabled state is reflected in semantics
 * - Loading state suppresses onClick and announces "Loading"
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PrimaryButtonSmokeTest {
    @get:Rule
    val rule = createComposeRule()

    // ── Rendering ─────────────────────────────────────────────────────────────

    @Test
    fun `button is displayed and enabled by default`() {
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "Submit", onClicked = {})
            }
        }
        rule
            .onNodeWithContentDescription("Submit")
            .assertIsDisplayed()
            .assertIsEnabled()
    }

    @Test
    fun `button has Button semantics role`() {
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "Sign In", onClicked = {})
            }
        }
        rule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertExists()
    }

    // ── Click behaviour ───────────────────────────────────────────────────────

    @Test
    fun `single tap fires onClick exactly once`() {
        var clickCount = 0
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "Go", onClicked = { clickCount++ })
            }
        }
        rule.onNodeWithContentDescription("Go").performClick()
        rule.waitForIdle()
        assert(clickCount == 1) { "Expected 1 click, got $clickCount" }
    }

    @Test
    fun `rapid double tap is throttled to single click`() {
        var clickCount = 0
        rule.setContent {
            AppTheme {
                // throttleTimeMs = 500ms — second click within 500ms must be ignored
                PrimaryButton(title = "Tap", onClicked = { clickCount++ }, throttleTimeMs = 500L)
            }
        }
        // Perform two rapid clicks in the same test step (no delay between them)
        rule.onNodeWithContentDescription("Tap").performClick()
        rule.onNodeWithContentDescription("Tap").performClick()
        rule.waitForIdle()
        assert(clickCount == 1) { "Throttle failed — expected 1 click, got $clickCount" }
    }

    // ── Disabled state ────────────────────────────────────────────────────────

    @Test
    fun `disabled button is not enabled in semantics`() {
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "Disabled", onClicked = {}, enabled = false)
            }
        }
        rule.onNodeWithContentDescription("Disabled").assertIsNotEnabled()
    }

    @Test
    fun `disabled button does not fire onClick`() {
        var clicked = false
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "NoOp", onClicked = { clicked = true }, enabled = false)
            }
        }
        rule.onNodeWithContentDescription("NoOp").performClick()
        rule.waitForIdle()
        assert(!clicked) { "Disabled button should not fire onClick" }
    }

    // ── Loading state ─────────────────────────────────────────────────────────

    @Test
    fun `loading state announces Loading via stateDescription`() {
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "Saving", onClicked = {}, isLoading = true)
            }
        }
        rule
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription))
            .assertExists()
    }

    @Test
    fun `loading button is not enabled`() {
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "Loading", onClicked = {}, isLoading = true)
            }
        }
        rule.onNodeWithContentDescription("Loading").assertIsNotEnabled()
    }
}
