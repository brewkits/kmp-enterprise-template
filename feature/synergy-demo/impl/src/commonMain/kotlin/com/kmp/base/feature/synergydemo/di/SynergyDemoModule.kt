package com.kmp.base.feature.synergydemo.di

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import com.kmp.base.feature.synergydemo.api.SynergyDemoFeatureApi
import com.kmp.base.feature.synergydemo.impl.SynergyDemoFeatureImpl
import com.kmp.base.feature.synergydemo.presentation.SynergyDemoViewModel

val synergyDemoModule = module {
    viewModel {
        SynergyDemoViewModel(get())
    }
    single<SynergyDemoFeatureApi> { SynergyDemoFeatureImpl() }
}
