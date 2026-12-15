package com.kmp.base.feature.authotp.di

import com.kmp.base.feature.authotp.api.AuthOtpFeatureApi
import com.kmp.base.feature.authotp.api.OtpRepository
import com.kmp.base.feature.authotp.data.remote.OtpRemoteDataSource
import com.kmp.base.feature.authotp.data.repository.OtpRepositoryImpl
import com.kmp.base.feature.authotp.impl.AuthOtpFeatureImpl
import com.kmp.base.feature.authotp.presentation.OtpViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

val otpModule = module {
    singleOf(::OtpRemoteDataSource)
    singleOf(::OtpRepositoryImpl) bind OtpRepository::class

    viewModel { params -> OtpViewModel(otpRepository = get(), session = params.get()) }

    singleOf(::AuthOtpFeatureImpl) bind AuthOtpFeatureApi::class
}
