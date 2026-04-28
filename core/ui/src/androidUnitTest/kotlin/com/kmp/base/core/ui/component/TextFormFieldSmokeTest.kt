package com.kmp.base.core.ui.component

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.kmp.base.core.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Smoke tests for [TextFormField].
 *
 * Covers the golden-path rendering contract:
 * - Title label is displayed
 * - Placeholder is visible when value is empty
 * - Error text and error semantics are announced
 * - onValueChange fires on input
 * - Password mode shows toggle icon and hides/reveals text
 *
 * Note: passwordShowLabel / passwordHideLabel are passed as plain strings to bypass
 * the CMP resource ContentProvider initialization that Robolectric does not run.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], packageName = "com.kmp.base.core.ui")
class TextFormFieldSmokeTest {
    @get:Rule
    val rule = createComposeRule()

    // ── Rendering ─────────────────────────────────────────────────────────────

    @Test
    fun `title label is displayed when provided`() {
        rule.setContent {
            AppTheme {
                TextFormField(value = "", onValueChange = {}, title = "Email")
            }
        }
        rule.onNodeWithText("Email").assertIsDisplayed()
    }

    @Test
    fun `placeholder is visible when value is empty`() {
        rule.setContent {
            AppTheme {
                TextFormField(value = "", onValueChange = {}, placeholder = "Enter email")
            }
        }
        rule.onNodeWithText("Enter email").assertIsDisplayed()
    }

    @Test
    fun `placeholder is not visible when value is set`() {
        rule.setContent {
            AppTheme {
                TextFormField(value = "user@test.com", onValueChange = {}, placeholder = "Enter email")
            }
        }
        rule.onNodeWithText("Enter email").assertDoesNotExist()
    }

    // ── Error state ───────────────────────────────────────────────────────────

    @Test
    fun `error text is displayed when errorText is set`() {
        rule.setContent {
            AppTheme {
                TextFormField(value = "", onValueChange = {}, errorText = "Invalid email")
            }
        }
        rule.onNodeWithText("Invalid email").assertIsDisplayed()
    }

    @Test
    fun `error semantics node exists when errorText is set`() {
        rule.setContent {
            AppTheme {
                TextFormField(value = "", onValueChange = {}, errorText = "Required")
            }
        }
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)).assertExists()
    }

    @Test
    fun `no error semantics when errorText is null`() {
        rule.setContent {
            AppTheme {
                TextFormField(value = "", onValueChange = {})
            }
        }
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)).assertDoesNotExist()
    }

    // ── Input behaviour ───────────────────────────────────────────────────────

    @Test
    fun `onValueChange fires when user types`() {
        var captured = ""
        rule.setContent {
            AppTheme {
                TextFormField(value = captured, onValueChange = { captured = it })
            }
        }
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText))
            .performTextInput("hello")
        rule.waitForIdle()
        assert(captured == "hello") { "Expected 'hello', got '$captured'" }
    }

    // ── Password mode ─────────────────────────────────────────────────────────

    @Test
    fun `password toggle icon is shown in password mode`() {
        rule.setContent {
            AppTheme {
                TextFormField(
                    value = "",
                    onValueChange = {},
                    isPassword = true,
                    passwordShowLabel = "Show password",
                    passwordHideLabel = "Hide password",
                )
            }
        }
        rule.onNodeWithContentDescription("Show password").assertIsDisplayed()
    }

    @Test
    fun `password toggle icon is not shown in normal mode`() {
        rule.setContent {
            AppTheme {
                TextFormField(value = "", onValueChange = {}, isPassword = false)
            }
        }
        rule.onNodeWithContentDescription("Show password").assertDoesNotExist()
        rule.onNodeWithContentDescription("Hide password").assertDoesNotExist()
    }

    @Test
    fun `password toggle changes icon label on click`() {
        rule.setContent {
            AppTheme {
                TextFormField(
                    value = "secret",
                    onValueChange = {},
                    isPassword = true,
                    passwordShowLabel = "Show password",
                    passwordHideLabel = "Hide password",
                )
            }
        }
        rule.onNodeWithContentDescription("Show password").assertExists()
        rule.onNodeWithContentDescription("Show password").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Hide password").assertExists()
    }
}
