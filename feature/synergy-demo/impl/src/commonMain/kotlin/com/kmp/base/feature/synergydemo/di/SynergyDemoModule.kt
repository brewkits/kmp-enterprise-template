package com.kmp.base.feature.synergydemo.di

import com.kmp.base.feature.synergydemo.api.SynergyDemoFeatureApi
import com.kmp.base.feature.synergydemo.data.StressLab
import com.kmp.base.feature.synergydemo.impl.SynergyDemoFeatureImpl
import com.kmp.base.feature.synergydemo.presentation.SynergyDemoViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val synergyDemoModule = module {
    single { StressLab(networkClient = get(), errorNormalizer = get(), tools = get()) }
    viewModel { SynergyDemoViewModel(get()) }
    single<SynergyDemoFeatureApi> { SynergyDemoFeatureImpl() }
}
