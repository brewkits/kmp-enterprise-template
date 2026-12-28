package com.kmp.base.feature.onboarding.di

import com.kmp.base.feature.onboarding.api.OnboardingRepository
import com.kmp.base.feature.onboarding.data.repository.OnboardingRepositoryImpl
import com.kmp.base.feature.onboarding.presentation.OnboardingViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

val onboardingModule = module {
    singleOf(::OnboardingRepositoryImpl) bind OnboardingRepository::class
    viewModel { OnboardingViewModel(get()) }
}
