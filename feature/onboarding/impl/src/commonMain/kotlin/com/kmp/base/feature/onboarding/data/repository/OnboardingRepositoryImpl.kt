package com.kmp.base.feature.onboarding.data.repository

import com.kmp.base.core.storage.SecureStorage
import com.kmp.base.feature.onboarding.api.OnboardingRepository

private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"

class OnboardingRepositoryImpl(
    private val secureStorage: SecureStorage,
) : OnboardingRepository {

    override suspend fun isOnboardingCompleted(): Boolean =
        secureStorage.getBoolean(KEY_ONBOARDING_COMPLETED) == true

    override suspend fun markOnboardingCompleted() {
        secureStorage.saveBoolean(KEY_ONBOARDING_COMPLETED, true)
    }

    override suspend fun resetOnboarding() {
        secureStorage.remove(KEY_ONBOARDING_COMPLETED)
    }
}
