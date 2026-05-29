package com.kmp.base.feature.synergydemo.api

import androidx.compose.runtime.Composable
import com.kmp.base.core.navigation.NavRoute

interface SynergyDemoFeatureApi {
    val route: NavRoute

    @Composable
    fun SynergyScreen()
}
