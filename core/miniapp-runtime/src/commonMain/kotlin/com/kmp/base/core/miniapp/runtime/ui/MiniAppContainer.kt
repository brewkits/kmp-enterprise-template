package com.kmp.base.core.miniapp.runtime.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.kmp.base.core.miniapp.runtime.MiniAppManager
import com.kmp.base.core.ui.components.FeatureErrorBoundary
import org.koin.compose.koinInject

import androidx.compose.runtime.DisposableEffect

@Composable
fun MiniAppContainer(manager: MiniAppManager = koinInject()) {
    val activeApp by manager.activeApp.collectAsState()

    activeApp?.let { app ->
        FeatureErrorBoundary(
            featureName = app.manifest.name,
            onReset = { manager.closeCurrentApp() },
            module = "mini-app ${app.manifest.id}"
        ) {
            app.Content(params = emptyMap())
        }

        // Auto-close scope when the MiniApp leaves the screen/composition
        // This prevents memory leaks and ensures Sandboxing remains effective even if dev forgets to close it manually.
        DisposableEffect(app) {
            onDispose {
                // If the app is still active when leaving composition, close it
                if (manager.activeApp.value == app) {
                    manager.closeCurrentApp()
                }
            }
        }
    }
}
