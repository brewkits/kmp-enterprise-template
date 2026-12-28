package com.kmp.base.feature.onboarding.presentation

import com.kmp.base.core.ui.testing.ScreenAccessibilityTest
import com.kmp.base.feature.onboarding.api.DEFAULT_ONBOARDING_STEPS
import io.mockk.mockk
import org.junit.Test

/** Labels for screen readers and room for large text; see [ScreenAccessibilityTest]. */
class OnboardingAccessibilityTest(
    fontScale: Float,
) : ScreenAccessibilityTest(fontScale) {
    @Test
    fun everyStepPasses() {
        val viewModel = OnboardingViewModel(mockk(relaxed = true))
        assertAccessible("Next") { OnboardingPage(viewModel) }
        repeat(DEFAULT_ONBOARDING_STEPS.size - 1) {
            viewModel.onNextClick()
            compose.waitUntil { viewModel.state.value.currentIndex == it + 1 }
            assertAccessible()
        }
    }
}
