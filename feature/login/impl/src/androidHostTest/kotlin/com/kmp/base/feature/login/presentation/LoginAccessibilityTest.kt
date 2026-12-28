package com.kmp.base.feature.login.presentation

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.ui.testing.ScreenAccessibilityTest
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Test

/** Labels for screen readers and room for large text; see [ScreenAccessibilityTest]. */
class LoginAccessibilityTest(
    fontScale: Float,
) : ScreenAccessibilityTest(fontScale) {
    private val biometrics = mockk<BiometricAuthManager> { coEvery { isAvailable() } returns true }

    private fun viewModel() =
        LoginViewModel(
            loginUseCase = mockk(relaxed = true),
            biometricAuthManager = biometrics,
            navigator = mockk(relaxed = true),
            sessionManager = mockk(relaxed = true),
        )

    @Test
    fun theFormPasses() = assertAccessible("Password") { LoginPage(viewModel()) }

    @Test
    fun theFormWithErrorsPasses() {
        val viewModel = viewModel()
        assertAccessible("Password") { LoginPage(viewModel) }
        viewModel.onEmailChanged("not an address")
        viewModel.login()
        assertAccessible()
    }

    @Test
    fun theButtonThatShowsThePasswordSaysWhatItWillDo() {
        assertAccessible("Password") { LoginPage(viewModel()) }
        compose.onNodeWithContentDescription("Show password").performClick()
        compose.onNodeWithContentDescription("Hide password").assertExists()
    }
}
