package com.kmp.base.core.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.a11y_loading
import org.jetbrains.compose.resources.stringResource

/**
 * Stands in for a button's text while it works. It says "Loading" to screen readers: without the
 * text, the button would have no name at all.
 */
@Composable
fun ButtonSpinner(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    val loading = stringResource(Res.string.a11y_loading)
    CircularProgressIndicator(
        color = color,
        strokeWidth = 2.dp,
        modifier = modifier.size(size).semantics { contentDescription = loading },
    )
}
