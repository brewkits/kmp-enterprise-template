package com.kmp.base.core.ui.sdui

import androidx.compose.runtime.Composable

/**
 * Entry point for rendering Server-Driven UI.
 * Call this Composable and pass the root [SduiComponent] parsed from Server JSON.
 */
@Composable
fun SduiRenderer(component: SduiComponent?) {
    if (component == null) return

    SduiComponentRegistry.build(
        type = component.type,
        props = component.props,
        children = component.children
    )
}
