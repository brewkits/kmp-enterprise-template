package com.kmp.base.core.ui.component

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.kmp.base.core.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Roborazzi screenshot snapshots for [TextFormField].
 *
 * Run with: ./gradlew :core:ui:recordRoborazziDebug   (update baselines)
 *           ./gradlew :core:ui:verifyRoborazziDebug    (assert no visual regressions)
 *
 * Baselines are stored in src/test/snapshots/ and committed to git.
 * BA/PM can review UI diffs in PRs without running the app.
 *
 * Note: passwordShowLabel / passwordHideLabel are passed as plain strings to bypass
 * the CMP resource ContentProvider initialization that Robolectric does not run.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TextFormFieldScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun snapshot_empty_state() {
        rule.setContent {
            AppTheme {
                TextFormField(
                    value = "",
                    onValueChange = {},
                    title = "Email",
                    placeholder = "you@example.com",
                )
            }
        }
        rule.onRoot().captureRoboImage(
            "src/test/snapshots/images/TextFormField_empty.png",
            roborazziOptions = SnapshotOptions
        )
    }

    @Test
    fun snapshot_with_value() {
        rule.setContent {
            AppTheme {
                TextFormField(
                    value = "user@example.com",
                    onValueChange = {},
                    title = "Email",
                )
            }
        }
        rule.onRoot().captureRoboImage(
            "src/test/snapshots/images/TextFormField_filled.png",
            roborazziOptions = SnapshotOptions
        )
    }

    @Test
    fun snapshot_error_state() {
        rule.setContent {
            AppTheme {
                TextFormField(
                    value = "bad-email",
                    onValueChange = {},
                    title = "Email",
                    errorText = "Enter a valid email address",
                )
            }
        }
        rule.onRoot().captureRoboImage(
            "src/test/snapshots/images/TextFormField_error.png",
            roborazziOptions = SnapshotOptions
        )
    }

    @Test
    fun snapshot_password_hidden() {
        rule.setContent {
            AppTheme {
                TextFormField(
                    value = "secret123",
                    onValueChange = {},
                    title = "Password",
                    isPassword = true,
                    passwordShowLabel = "Show password",
                    passwordHideLabel = "Hide password",
                )
            }
        }
        rule.onRoot().captureRoboImage(
            "src/test/snapshots/images/TextFormField_password_hidden.png",
            roborazziOptions = SnapshotOptions
        )
    }
}
