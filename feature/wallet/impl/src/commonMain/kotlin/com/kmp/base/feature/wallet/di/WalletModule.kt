package com.kmp.base.feature.wallet.di

import com.kmp.base.feature.wallet.api.WalletFeatureApi
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource
import com.kmp.base.feature.wallet.impl.WalletFeatureImpl
import com.kmp.base.feature.wallet.presentation.ActivityViewModel
import com.kmp.base.feature.wallet.presentation.WalletViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val walletModule = module {
    single { WalletRemoteDataSource(networkClient = get(), errorNormalizer = get()) }
    single<WalletFeatureApi> { WalletFeatureImpl() }
    viewModel { WalletViewModel(remote = get(), portfolio = get()) }
    viewModel { ActivityViewModel(remote = get()) }
}
