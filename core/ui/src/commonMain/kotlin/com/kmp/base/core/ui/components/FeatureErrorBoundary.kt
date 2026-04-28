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
                text = "Oops! Something went wrong in $featureName",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This service is temporarily unavailable. Our team has been notified.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = {
                errorState = null
                onReset()
            }) {
                Text("Try Again")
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
