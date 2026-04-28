package com.kmp.base.feature.login.di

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
import com.kmp.base.core.network.TokenProvider

/**
 * Koin DI module for Login feature
 *
 * Provides:
 * - AppTokenProvider: Token management (access token, refresh token)
 * - LoginRemoteDataSource: API calls for login
 * - LoginRepository: Login business logic
 * - LoginViewModel: Login UI logic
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
            tokenProvider = get(),
            loginRemoteDataSource = get(),
            userRepository = get(),
            localStorage = get()
        )
    }

    // ViewModel — Explicit factory to handle CoroutineDispatcher default value
    viewModel {
        LoginViewModel(
            loginRepository = get(),
            biometricAuthManager = get(),
            navigator = get(),
            sessionManager = get()
        )
    }

    // Feature API
    single<LoginFeatureApi> { LoginFeatureImpl() }
}
