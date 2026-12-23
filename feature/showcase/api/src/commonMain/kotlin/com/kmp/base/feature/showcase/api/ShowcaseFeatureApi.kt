package com.kmp.base.feature.showcase.api

import androidx.compose.runtime.Composable

/**
 * The "under the hood" layer of the demo: a floating button that opens the chaos panel and
 * the network inspector. It draws nothing in staging and production builds.
 */
interface ShowcaseFeatureApi {
    /** Place once, above the app's content (last child of the root Box). */
    @Composable
    fun ShowcaseOverlay()
}
