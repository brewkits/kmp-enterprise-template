package com.kmp.base.feature.wallet.di

import com.kmp.base.feature.wallet.api.WalletFeatureApi
import com.kmp.base.feature.wallet.data.RoomWalletCache
import com.kmp.base.feature.wallet.data.WalletCache
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource
import com.kmp.base.feature.wallet.impl.WalletFeatureImpl
import com.kmp.base.feature.wallet.presentation.ActivityViewModel
import com.kmp.base.feature.wallet.presentation.WalletViewModel
import org.koin.core.module.dsl.viewModel
import com.kmp.base.core.common.sync.OutboxTaskHandler
import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.feature.wallet.data.BiometricTransferAuthorizer
import com.kmp.base.feature.wallet.data.RoomTransferQueue
import com.kmp.base.feature.wallet.data.TransferQueue
import org.koin.dsl.binds
import org.koin.dsl.module

val walletModule = module {
    single { WalletRemoteDataSource(networkClient = get(), errorNormalizer = get()) }
    single<WalletCache> { RoomWalletCache(databaseManager = get()) }
    single<WalletFeatureApi> { WalletFeatureImpl() }
    // The queue is also the outbox handler for its tasks (bound as OutboxTaskHandler, so
    // SyncWorker's getAll() finds it next to the push-token handler).
    single {
        val koin = getKoin()
        RoomTransferQueue(databaseManager = get(), remote = get(), syncWorker = { koin.get<SyncWorker>() })
    } binds arrayOf(TransferQueue::class, OutboxTaskHandler::class)
    viewModel {
        WalletViewModel(
            remote = get(),
            portfolio = get(),
            cache = get(),
            queue = get(),
            authorizer = BiometricTransferAuthorizer(biometrics = get()),
        )
    }
    viewModel { ActivityViewModel(remote = get()) }
}
