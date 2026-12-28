package com.kmp.base.feature.synergydemo.impl

import androidx.compose.runtime.Composable
import com.kmp.base.feature.synergydemo.api.SynergyDemoFeatureApi
import com.kmp.base.feature.synergydemo.presentation.view.SynergyDemoPage
import com.kmp.base.core.navigation.NavRoute
import org.koin.compose.viewmodel.koinViewModel

class SynergyDemoFeatureImpl : SynergyDemoFeatureApi {
    override val route: NavRoute = NavRoute.SynergyDemo

    @Composable
    override fun SynergyScreen() {
        SynergyDemoPage(koinViewModel())
    }
}
