package com.kmp.base.core.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.action_retry
import com.kmp.base.core.ui.feature_error_body
import com.kmp.base.core.ui.feature_error_title
import org.jetbrains.compose.resources.stringResource

/**
 * CompositionLocal to report UI-level errors from anywhere in the tree.
 */
val LocalFeatureErrorHandler = staticCompositionLocalOf<((Throwable) -> Unit)?> { null }

/**
 * A Composable that manages the error state for a feature.
 * Provides a [LocalFeatureErrorHandler] to its children to capture async or event errors.
 */
@Composable
fun FeatureErrorBoundary(
    featureName: String,
    onReset: () -> Unit,
    content: @Composable () -> Unit
) {
    var errorState by remember { mutableStateOf<Throwable?>(null) }

    if (errorState != null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(Res.string.feature_error_title, featureName),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                // No "our team has been notified": nothing here reports the error.
                text = stringResource(Res.string.feature_error_body),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = {
                errorState = null
                onReset()
            }) {
                Text(stringResource(Res.string.action_retry))
            }
        }
    } else {
        CompositionLocalProvider(LocalFeatureErrorHandler provides { errorState = it }) {
            // Note: try-catch doesn't catch exceptions during recomposition.
            // This wrapper primarily handles errors reported via LocalFeatureErrorHandler.
            content()
        }
    }
}
