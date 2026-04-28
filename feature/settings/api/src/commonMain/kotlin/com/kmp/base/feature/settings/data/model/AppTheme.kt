package com.kmp.base.feature.settings.data.model

enum class AppTheme {
    LIGHT,
    DARK;

    companion object {
        /**
         * Converts a stored [AppTheme.name] back to the enum entry safely.
         *
         * Returns `null` (not a default) when [name] is unrecognised so that callers
         * can substitute their own default rather than having an incorrect theme applied.
         */
        fun fromName(name: String?): AppTheme? {
            if (name == null) return null
            return entries.find { it.name.equals(name, ignoreCase = true) }.also {
                if (it == null) {
                    com.kmp.base.core.logger.AppLogger.w(
                        "AppTheme",
                        "Unrecognized stored theme name '$name' — treating as unset. " +
                            "This usually means an enum member was renamed after the value was persisted."
                    )
                }
            }
        }
    }
}
