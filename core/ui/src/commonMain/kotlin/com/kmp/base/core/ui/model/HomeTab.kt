package com.kmp.base.core.ui.model

import kotlinx.serialization.Serializable

/**
 * Common UI Model for Home Tabs.
 * Placed in :core:ui to avoid circular dependencies between features.
 */
@Serializable
enum class HomeTab {
    WALLET,
    MARKET,
    PORTFOLIO,
    APPS,
    SETTINGS
}
