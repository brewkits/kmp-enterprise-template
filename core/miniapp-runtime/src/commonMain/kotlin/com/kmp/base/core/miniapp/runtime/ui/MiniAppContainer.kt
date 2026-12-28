package com.kmp.base.core.miniapp.runtime.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.kmp.base.core.miniapp.runtime.MiniAppManager
import com.kmp.base.core.ui.components.FeatureErrorBoundary
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.koinInject

import androidx.compose.runtime.DisposableEffect

@Composable
fun MiniAppContainer(manager: MiniAppManager = koinInject()) {
    val running by manager.running.collectAsState()

    running?.let { current ->
        val app = current.app
        FeatureErrorBoundary(
            featureName = app.manifest.name,
            onReset = { manager.closeCurrentApp() },
            module = "mini-app ${app.manifest.id}"
        ) {
            // koinInject() inside the mini-app resolves from its own Koin, never the host's.
            KoinIsolatedContext(current.koin) { app.Content(params = emptyMap()) }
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
