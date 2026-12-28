package com.kmp.base.feature.onboarding.api

import com.kmp.base.core.common.model.DataResult
import kotlinx.coroutines.flow.Flow

/** Contract for managing first-time user onboarding state. */
interface OnboardingRepository {
    /** True if the user has already completed onboarding. */
    suspend fun isOnboardingCompleted(): Boolean

    /** Mark onboarding as completed (persisted across app restarts). */
    suspend fun markOnboardingCompleted()

    /** Reset onboarding state (useful for testing / re-onboarding flows). */
    suspend fun resetOnboarding()
}

/** A single step in the onboarding carousel. */
data class OnboardingStep(
    val id: String,
    val titleKey: String,
    val descriptionKey: String,
    val illustrationAsset: String,
)

/** Built-in steps for the default onboarding flow. */
val DEFAULT_ONBOARDING_STEPS = listOf(
    OnboardingStep(
        id = "welcome",
        titleKey = "onboarding.welcome.title",
        descriptionKey = "onboarding.welcome.desc",
        illustrationAsset = "onboarding_welcome",
    ),
    OnboardingStep(
        id = "security",
        titleKey = "onboarding.security.title",
        descriptionKey = "onboarding.security.desc",
        illustrationAsset = "onboarding_security",
    ),
    OnboardingStep(
        id = "markets",
        titleKey = "onboarding.markets.title",
        descriptionKey = "onboarding.markets.desc",
        illustrationAsset = "onboarding_markets",
    ),
    OnboardingStep(
        id = "ready",
        titleKey = "onboarding.ready.title",
        descriptionKey = "onboarding.ready.desc",
        illustrationAsset = "onboarding_ready",
    ),
)
