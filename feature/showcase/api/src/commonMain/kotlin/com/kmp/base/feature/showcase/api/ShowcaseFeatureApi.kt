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

    /**
     * Wrap the app's screens once. While the panel's X-ray switch is on, every `XRayFrame`
     * inside names the Gradle module behind its screen; otherwise this is [content] itself.
     */
    @Composable
    fun XRayScope(content: @Composable () -> Unit)

    /**
     * The brand picked in the panel's white-label switcher, or null to keep the build's own.
     * Always null outside demo and dev builds. It restyles the in-app UI only: launcher name,
     * icon and splash come from build resources.
     */
    @Composable
    fun selectedBrandId(): String?
}
