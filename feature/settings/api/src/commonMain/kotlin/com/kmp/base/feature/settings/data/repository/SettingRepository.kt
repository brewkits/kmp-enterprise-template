package com.kmp.base.feature.settings.data.repository

import kotlinx.coroutines.flow.StateFlow
import com.kmp.base.feature.settings.data.model.AppLanguage
import com.kmp.base.feature.settings.data.model.AppTheme

interface SettingRepository {
    val appLanguage: StateFlow<AppLanguage>
    val appTheme: StateFlow<AppTheme>

    suspend fun changeLanguage(newLang: AppLanguage)

    suspend fun changeTheme(newTheme: AppTheme)

    suspend fun getLanguage(): AppLanguage?

    suspend fun getTheme(): AppTheme?
}
