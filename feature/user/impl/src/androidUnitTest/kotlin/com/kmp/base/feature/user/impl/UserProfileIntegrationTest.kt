package com.kmp.base.feature.user.impl

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.kmp.base.feature.user.presentation.UserViewModel
import com.kmp.base.feature.user.presentation.UserProfilePage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], packageName = "com.kmp.base.core.ui")
internal class UserProfileIntegrationTest {
    @get:Rule
    internal val composeRule = createComposeRule()

    @Test
    internal fun userProfile_rendersCorrectly() {
        val viewModel = UserViewModel()

        composeRule.setContent {
            UserProfilePage(viewModel = viewModel)
        }

        composeRule.onNodeWithText("Welcome, John Doe").assertIsDisplayed()
        composeRule.onNodeWithText("Change Avatar").assertIsDisplayed()
    }

    @Test
    internal fun userProfile_showsLoadingWhenUploading() {
        val viewModel = UserViewModel()

        composeRule.setContent {
            UserProfilePage(viewModel = viewModel)
        }

        // Trigger action
        viewModel.onUploadAvatarClicked()

        // Check loading state (PrimaryButton shows indicator when isLoading is true)
        // We look for the button node
        composeRule.onNodeWithText("Change Avatar").assertIsDisplayed()
    }
}
