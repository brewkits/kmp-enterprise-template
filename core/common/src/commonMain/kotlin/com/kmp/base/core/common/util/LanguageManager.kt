package com.kmp.base.core.common.util

/**
 * Interface for managing application language/locale state and persistence.
 * Implementations should handle platform-specific logic like AppCompatDelegate (Android)
 * or NSUserDefaults/AppleLanguages (iOS).
 */
interface LanguageManager {
    /**
     * Gets the current language code (e.g., "en", "vi").
     */
    fun getCurrentLanguage(): String

    /**
     * Sets the application language and persists it.
     * Note: On some platforms, this may require an app restart or
     * specific side effects to update the UI resources.
     */
    fun setLanguage(languageCode: String)
}
