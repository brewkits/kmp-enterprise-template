package com.kmp.base.feature.settings.data.local

import com.kmp.base.core.storage.LocalStorage

private object SettingStorageKeys {
    const val LANGUAGE = "app_language"
    const val THEME = "app_theme"
}

suspend fun LocalStorage.setLanguage(languageCode: String) {
    saveString(SettingStorageKeys.LANGUAGE, languageCode)
}

suspend fun LocalStorage.getLanguage(): String? {
    return getString(SettingStorageKeys.LANGUAGE)
}

suspend fun LocalStorage.setTheme(themeCode: String) {
    saveString(SettingStorageKeys.THEME, themeCode)
}

suspend fun LocalStorage.getTheme(): String? {
    return getString(SettingStorageKeys.THEME)
}
