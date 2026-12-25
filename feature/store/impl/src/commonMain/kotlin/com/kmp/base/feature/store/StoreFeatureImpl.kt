package com.kmp.base.feature.store

import androidx.compose.runtime.Composable
import com.kmp.base.feature.store.api.StoreFeatureApi
import com.kmp.base.feature.store.StoreScreen as StoreContent

class StoreFeatureImpl : StoreFeatureApi {
    @Composable
    override fun StoreScreen() = StoreContent()
}
