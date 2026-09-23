package com.kmp.base.core.ui.component

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.kmp.base.core.ui.theme.AppTheme
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AccessibilityTest {
    @get:Rule
    val rule = createComposeRule()

    // ── PrimaryButton ─────────────────────────────────────────────────────────

    @Test
    fun `PrimaryButton - contentDescription matches title`() {
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "Submit", onClicked = {})
            }
        }
        rule.onNodeWithContentDescription("Submit").assertExists()
    }

    @Test
    fun `PrimaryButton - has button role for screen readers`() {
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "Sign In", onClicked = {})
            }
        }
        rule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertExists()
    }

    @Test
    fun `PrimaryButton - disabled state is reflected in semantics`() {
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "Disabled", onClicked = {}, enabled = false)
            }
        }
        rule.onNodeWithContentDescription("Disabled").assertIsNotEnabled()
    }

    @Test
    fun `PrimaryButton - loading state announces to accessibility`() {
        rule.setContent {
            AppTheme {
                PrimaryButton(title = "Loading", onClicked = {}, isLoading = true)
            }
        }
        // stateDescription = "Loading" is set in semantics when isLoading = true
        rule
            .onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)
            ).assertExists()
    }

    // ── TextFormField ─────────────────────────────────────────────────────────

    @Test
    fun `TextFormField - title label is visible`() {
        rule.setContent {
            AppTheme {
                TextFormField(
                    value = "",
                    onValueChange = {},
                    title = "Email address",
                )
            }
        }
        rule.onNodeWithText("Email address").assertIsDisplayed()
    }

    @Test
    fun `TextFormField - error text is announced via semantics`() {
        rule.setContent {
            AppTheme {
                TextFormField(
                    value = "bad",
                    onValueChange = {},
                    title = "Email",
                    errorText = "Invalid email format",
                )
            }
        }
        // The error text must be visible and the semantics error key set
        rule.onNodeWithText("Invalid email format").assertIsDisplayed()
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)).assertExists()
    }

    @Test
    fun `TextFormField - no error state does not announce error`() {
        rule.setContent {
            AppTheme {
                TextFormField(
                    value = "user@example.com",
                    onValueChange = {},
                    title = "Email",
                )
            }
        }
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)).assertDoesNotExist()
    }

    @Ignore("CMP stringResource requires ComposeResourcesInitializer ContentProvider which Robolectric does not run")
    @Test
    fun `TextFormField - password toggle icon has descriptive contentDescription`() {
        rule.setContent {
            AppTheme {
                TextFormField(
                    value = "secret",
                    onValueChange = {},
                    isPassword = true,
                )
            }
        }
        // The show/hide password icon must have a meaningful content description
        rule
            .onNodeWithContentDescription("Show password", useUnmergedTree = true)
            .assertExists()
    }
}
