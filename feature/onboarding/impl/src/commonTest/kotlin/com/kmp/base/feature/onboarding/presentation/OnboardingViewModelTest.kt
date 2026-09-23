package com.kmp.base.feature.onboarding.presentation

import com.kmp.base.feature.onboarding.api.DEFAULT_ONBOARDING_STEPS
import com.kmp.base.feature.onboarding.api.OnboardingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeOnboardingRepository : OnboardingRepository {
        var completed = false

        override suspend fun isOnboardingCompleted() = completed

        override suspend fun markOnboardingCompleted() {
            completed = true
        }

        override suspend fun resetOnboarding() {
            completed = false
        }
    }

    private lateinit var fakeRepo: FakeOnboardingRepository
    private lateinit var viewModel: OnboardingViewModel

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeRepo = FakeOnboardingRepository()
        viewModel = OnboardingViewModel(fakeRepo, testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state shows first step and not last`() =
        runTest(testDispatcher) {
            assertEquals(0, viewModel.state.value.currentIndex)
            assertEquals(DEFAULT_ONBOARDING_STEPS.size > 1, !viewModel.state.value.isLastStep)
            assertFalse(viewModel.state.value.isCompleting)
        }

    @Test
    fun `onNextClick advances to next step`() =
        runTest(testDispatcher) {
            viewModel.onNextClick()
            advanceUntilIdle()
            assertEquals(1, viewModel.state.value.currentIndex)
        }

    @Test
    fun `onBackClick decrements step`() =
        runTest(testDispatcher) {
            viewModel.onNextClick()
            advanceUntilIdle()
            viewModel.onBackClick()
            advanceUntilIdle()
            assertEquals(0, viewModel.state.value.currentIndex)
        }

    @Test
    fun `onBackClick on first step stays at 0`() =
        runTest(testDispatcher) {
            viewModel.onBackClick()
            advanceUntilIdle()
            assertEquals(0, viewModel.state.value.currentIndex)
        }

    @Test
    fun `reaching last step sets isLastStep true`() =
        runTest(testDispatcher) {
            val lastIndex = DEFAULT_ONBOARDING_STEPS.size - 1
            repeat(lastIndex) {
                viewModel.onNextClick()
                advanceUntilIdle()
            }
            assertTrue(viewModel.state.value.isLastStep)
            assertEquals(lastIndex, viewModel.state.value.currentIndex)
        }

    @Test
    fun `onSkipClick marks onboarding completed`() =
        runTest(testDispatcher) {
            viewModel.onSkipClick()
            advanceUntilIdle()
            assertTrue(fakeRepo.completed)
        }

    @Test
    fun `onNextClick on last step marks completed`() =
        runTest(testDispatcher) {
            // Navigate to last step
            repeat(DEFAULT_ONBOARDING_STEPS.size - 1) {
                viewModel.onNextClick()
                advanceUntilIdle()
            }
            // Tap Next on last step — should complete
            viewModel.onNextClick()
            advanceUntilIdle()
            assertTrue(fakeRepo.completed)
        }
}
