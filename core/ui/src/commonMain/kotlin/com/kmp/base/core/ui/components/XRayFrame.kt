package com.kmp.base.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/**
 * Whether [XRayFrame]s draw their module labels. Off unless the demo's X-ray switch provides
 * true, so every other build, screenshot test and UI flow renders exactly as before.
 */
val LocalXRayLabels = compositionLocalOf { false }

private val XRayColor = Color(0xFFFF4D8D)

/**
 * Marks [content] as the screen of Gradle module [module] (for example `:feature:market:impl`).
 * With X-ray on, a thin outline and a label in the top-end corner name the module; neither
 * takes touches. The wrapper passes its constraints through unchanged and keeps [content] at
 * the same place in the composition either way, so switching labels keeps scroll and other
 * remembered state.
 */
@Composable
fun XRayFrame(
    module: String,
    content: @Composable () -> Unit
) {
    Box(propagateMinConstraints = true) {
        content()
        if (LocalXRayLabels.current) XRayLabel(module)
    }
}

@Composable
private fun BoxScope.XRayLabel(module: String) {
    Box(Modifier.matchParentSize().border(1.5.dp, XRayColor))
    Text(
        text = module,
        // The frame may hand every child its own minimum size; wrapContentSize lets the label
        // shrink back to its text in the corner either way.
        modifier = Modifier
            .align(Alignment.TopEnd)
            .wrapContentSize(Alignment.TopEnd)
            .background(XRayColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
        fontFamily = FontFamily.Monospace,
    )
}
