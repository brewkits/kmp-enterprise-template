package com.kmp.base.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity

private const val LARGE_FONT_SCALE = 1.3f

/** The user's font size is so large that two texts no longer fit beside each other on a phone. */
@Composable
fun isLargeFont(): Boolean = LocalDensity.current.fontScale > LARGE_FONT_SCALE

/**
 * A list row's text ([start]) and its value ([end], such as an amount). With a large font the
 * value goes under the text: beside it, the words would be broken in the middle.
 */
@Composable
fun SideBySide(
    modifier: Modifier = Modifier,
    start: @Composable ColumnScope.() -> Unit,
    end: @Composable ColumnScope.() -> Unit,
) {
    if (isLargeFont()) {
        Column(modifier) {
            start()
            end()
        }
    } else {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), content = start)
            Column(horizontalAlignment = Alignment.End, content = end)
        }
    }
}
