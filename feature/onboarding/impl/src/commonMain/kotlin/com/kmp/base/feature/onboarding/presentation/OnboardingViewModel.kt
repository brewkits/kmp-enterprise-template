package com.kmp.base.feature.onboarding.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.feature.onboarding.api.DEFAULT_ONBOARDING_STEPS
import com.kmp.base.feature.onboarding.api.OnboardingRepository
import com.kmp.base.feature.onboarding.api.OnboardingStep
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

@Immutable
data class OnboardingState(
    val steps: List<OnboardingStep> = DEFAULT_ONBOARDING_STEPS,
    val currentIndex: Int = 0,
    val isLastStep: Boolean = false,
    val isCompleting: Boolean = false,
)

sealed class OnboardingSideEffect {
    data object NavigateToHome : OnboardingSideEffect()
}

class OnboardingViewModel(
    private val onboardingRepository: OnboardingRepository,
    backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : BaseMviViewModel<OnboardingState, OnboardingSideEffect>(
        initialState = OnboardingState(
            isLastStep = DEFAULT_ONBOARDING_STEPS.size == 1,
        ),
        backgroundDispatcher = backgroundDispatcher,
    ) {
    fun onNextClick() {
        execute {
            val next = state.currentIndex + 1
            if (next >= state.steps.size) {
                completeOnboarding()
            } else {
                reduce {
                    copy(
                        currentIndex = next,
                        isLastStep = next == steps.size - 1,
                    )
                }
            }
        }
    }

    fun onSkipClick() {
        execute { completeOnboarding() }
    }

    fun onBackClick() {
        execute {
            val prev = (state.currentIndex - 1).coerceAtLeast(0)
            reduce {
                copy(
                    currentIndex = prev,
                    isLastStep = false,
                )
            }
        }
    }

    private fun completeOnboarding() {
        execute {
            reduce { copy(isCompleting = true) }
            launchEffect {
                onboardingRepository.markOnboardingCompleted()
                execute {
                    postSideEffect(OnboardingSideEffect.NavigateToHome)
                    reduce { copy(isCompleting = false) }
                }
            }
        }
    }
}
