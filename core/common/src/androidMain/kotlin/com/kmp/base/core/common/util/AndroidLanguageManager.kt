package com.kmp.base.core.common.util

import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

class AndroidLanguageManager : LanguageManager {
    override fun getCurrentLanguage(): String =
        AppCompatDelegate.getApplicationLocales()[0]?.language
            ?: Locale.getDefault().language

    override fun setLanguage(languageCode: String) {
        val appLocale: LocaleListCompat = LocaleListCompat.forLanguageTags(languageCode)
        // AppCompatDelegate may only be called on the main thread; callers run on background
        // dispatchers.
        if (Looper.myLooper() == Looper.getMainLooper()) {
            AppCompatDelegate.setApplicationLocales(appLocale)
        } else {
            Handler(Looper.getMainLooper()).post { AppCompatDelegate.setApplicationLocales(appLocale) }
        }
    }
}
