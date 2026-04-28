package com.kmp.base.core.common.util

import platform.Foundation.NSUserDefaults
import platform.Foundation.setValue

class IosLanguageManager : LanguageManager {
    override fun getCurrentLanguage(): String {
        val languages = NSUserDefaults.standardUserDefaults.objectForKey("AppleLanguages") as? List<*>
        val firstLanguage = languages?.firstOrNull() as? String
        return firstLanguage?.take(2) ?: "en"
    }

    override fun setLanguage(languageCode: String) {
        NSUserDefaults.standardUserDefaults.setValue(listOf(languageCode), "AppleLanguages")
        NSUserDefaults.standardUserDefaults.synchronize()
        // Note: iOS usually requires an app restart to apply system-wide locale changes
        // but Compose Multiplatform will react to the CompositionLocal change.
    }
}
