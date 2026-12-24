package com.kmp.base.feature.wallet.impl

import androidx.compose.runtime.Composable
import com.kmp.base.feature.wallet.api.WalletFeatureApi
import com.kmp.base.feature.wallet.presentation.ActivityScreen as ActivityContent
import com.kmp.base.feature.wallet.presentation.WalletScreen as WalletContent

class WalletFeatureImpl : WalletFeatureApi {
    @Composable
    override fun WalletScreen() = WalletContent()

    @Composable
    override fun ActivityScreen() = ActivityContent()
}
