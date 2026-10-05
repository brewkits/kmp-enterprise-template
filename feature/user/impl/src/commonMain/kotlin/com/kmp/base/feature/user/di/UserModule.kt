package com.kmp.base.feature.user.di

import org.koin.dsl.module
import com.kmp.base.feature.user.api.UserRepository
import com.kmp.base.feature.user.data.repository.UserRepositoryImpl
import com.kmp.base.feature.user.data.remote.UserRemoteDataSource
import com.kmp.base.core.storage.AesCrypto
import com.kmp.base.core.storage.getPlatformAesCrypto
import com.kmp.base.core.common.security.EncryptionKeyProvider
import com.kmp.base.core.storage.SecureEncryptionKeyProvider
import com.kmp.base.feature.user.presentation.UserViewModel
import com.kmp.base.feature.user.api.UserFeatureApi
import com.kmp.base.feature.user.impl.UserFeatureImpl
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind

/**
 * Koin DI module for User feature
 */
val userModule = module {
    // Encryption
    single<EncryptionKeyProvider> { SecureEncryptionKeyProvider(get()) }
    single<AesCrypto> { getPlatformAesCrypto(get()) }

    // Remote data source
    factory {
        UserRemoteDataSource(
            networkClient = get(),
            errorNormalizer = get(),
            localStorage = get(),
            appFlavor = get<com.kmp.base.core.network.Environment>().flavor
        )
    }

    // Repository
    single<UserRepository> {
        UserRepositoryImpl(
            remoteDataSource = get(),
            // Resolved on first use, off the main thread: never block construction on the database.
            userDao = { get<com.kmp.base.core.database.DatabaseManager>().getDatabase().userDao() },
            localStorage = get(),
            crypto = get()
        )
    }

    // ViewModels
    viewModel { UserViewModel(getOrNull()) }

    // Feature API
    single<UserFeatureImpl> { UserFeatureImpl(get()) } bind UserFeatureApi::class
}
