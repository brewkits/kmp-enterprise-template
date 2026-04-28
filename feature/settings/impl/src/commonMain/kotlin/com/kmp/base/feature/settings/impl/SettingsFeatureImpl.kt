package com.kmp.base.feature.settings.impl

import androidx.compose.runtime.Composable
import com.kmp.base.feature.settings.api.SettingsFeatureApi
import com.kmp.base.feature.settings.presentation.SettingPage

class SettingsFeatureImpl : SettingsFeatureApi {
    @Composable
    override fun SettingsScreen() {
        SettingPage()
    }
}
