package com.kmp.base.feature.login.di

import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.Environment
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.dsl.bind
import com.kmp.base.feature.login.api.LoginFeatureApi
import com.kmp.base.feature.login.impl.LoginFeatureImpl
import com.kmp.base.feature.login.presentation.LoginViewModel
import com.kmp.base.feature.login.data.remote.AppTokenProvider
import com.kmp.base.feature.login.data.remote.LoginRemoteDataSource
import com.kmp.base.feature.login.data.repository.LoginRepository
import com.kmp.base.feature.login.data.repository.LoginRepositoryImpl
import com.kmp.base.feature.login.domain.usecase.LoginUseCase
import com.kmp.base.core.network.TokenProvider

/**
 * Koin DI module for Login feature
 */
val loginModule = module {
    // Token Provider
    single { AppTokenProvider(get()) } bind TokenProvider::class

    // Remote data source
    factory {
        LoginRemoteDataSource(
            networkClient = get(),
            errorNormalizer = get()
        )
    }

    // Repository
    single<LoginRepository> {
        LoginRepositoryImpl(
            loginRemoteDataSource = get()
        )
    }

    // Use Case
    factory {
        LoginUseCase(
            loginRepository = get(),
            tokenProvider = get(),
            localStorage = get()
        )
    }

    // ViewModel
    viewModel {
        LoginViewModel(
            loginUseCase = get(),
            biometricAuthManager = get(),
            navigator = get(),
            sessionManager = get(),
            prefillDemoCredentials = get<Environment>().flavor == AppFlavor.DEMO
        )
    }

    // Feature API
    single<LoginFeatureApi> { LoginFeatureImpl() }
}
