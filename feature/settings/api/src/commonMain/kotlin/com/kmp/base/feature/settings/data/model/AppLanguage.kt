package com.kmp.base.feature.settings.data.model

enum class AppLanguage(
    val code: String
) {
    JAPANESE("ja"),
    ENGLISH("en"),
    VIETNAMESE("vi");

    companion object {
        /**
         * Resolves a BCP-47 language tag (e.g. "ja-JP", "en-US") to the matching entry.
         *
         * Falls back to [JAPANESE] when no entry matches and logs a warning so
         * developers notice stale/invalid language codes rather than silently seeing
         * the wrong language. The fallback is intentional for production resilience —
         * remove the log-but-continue pattern only if you want a hard failure.
         */
        fun fromCode(code: String?): AppLanguage {
            val match = entries.find { code?.startsWith(it.code, ignoreCase = true) == true }
            if (match == null && code != null) {
                com.kmp.base.core.logger.AppLogger.w(
                    "AppLanguage",
                    "Unknown language code '$code' — falling back to JAPANESE. " +
                        "If this is a user-visible bug, the stored preference may be stale."
                )
            }
            return match ?: JAPANESE
        }

        /**
         * Converts a stored [AppLanguage.name] back to the enum entry safely.
         *
         * Unlike [valueOf], this never throws: if [name] no longer matches any entry
         * (e.g. an enum member was renamed between releases), it returns `null` so the
         * caller can fall back gracefully instead of crashing on app start.
         *
         * Always store enums by their [code] (e.g. "ja") — use this only when
         * reading legacy [name]-based storage.
         */
        fun fromName(name: String?): AppLanguage? {
            if (name == null) return null
            return entries.find { it.name.equals(name, ignoreCase = true) }.also {
                if (it == null) {
                    com.kmp.base.core.logger.AppLogger.w(
                        "AppLanguage",
                        "Unrecognized stored language name '$name' — treating as unset. " +
                            "This usually means an enum member was renamed after the value was persisted."
                    )
                }
            }
        }
    }
}
