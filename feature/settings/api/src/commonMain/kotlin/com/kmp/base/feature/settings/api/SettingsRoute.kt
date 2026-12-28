package com.kmp.base.feature.settings.api

import kotlinx.serialization.Serializable

/**
 * Navigation routes owned by the Settings feature.
 */
sealed interface SettingsRoute {
    @Serializable
    data object Main : SettingsRoute
}
