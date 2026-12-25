package com.kmp.base.feature.synergydemo.presentation.view

import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.mvi.collectAsEffect
import com.kmp.base.core.ui.mvi.CollectUiActions
import com.kmp.base.core.ui.mvi.LocalUiActionHandler
import com.kmp.base.core.common.mvi.UiAction
import com.kmp.base.feature.synergydemo.presentation.SynergyDemoSideEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.sdui.SduiRenderer
import com.kmp.base.feature.synergydemo.presentation.SynergyDemoViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SynergyDemoPage(viewModel: SynergyDemoViewModel) {
    val handleUiAction = LocalUiActionHandler.current
    CollectUiActions(viewModel)
    viewModel.sideEffect.collectAsEffect { effect ->
        when (effect) {
            is SynergyDemoSideEffect.ShowToast -> handleUiAction(UiAction.ShowToast(effect.message))
            else -> Unit
        }
    }
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(title = { Text("Industrial Gold Showcase") })
        }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. SDUI Section
            Card(
                modifier = Modifier.fillMaxWidth().height(150.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("🎨 SDUI Engine (Live JSON)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    if (state.sduiComponent == null) {
                        Button(onClick = { viewModel.loadSdui() }) { Text("Load Dynamic UI") }
                    } else {
                        SduiRenderer(state.sduiComponent)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 2. Resilience Section
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("🛡️ Resilience: 401 Avalanche", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.simulate401Avalanche() },
                        enabled = !state.isSimulatingAvalanche,
                        colors = ButtonDefaults.buttonColors(containerColor = AppTheme.colors.utilityNegative)
                    ) {
                        Text(if (state.isSimulatingAvalanche) "Mutex Guarding..." else "Trigger 10x 401 Errors")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 3. Performance Section
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("⚡ Performance: Zero-Jank Parsing", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Current Status: ${state.heavyDataSize}", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { viewModel.simulateHeavyParsing() }) {
                        Text("Parse 10,000 Items")
                    }
                    LinearProgressIndicator(
                        progress = { if (state.heavyDataSize == "Calculating...") 0.5f else 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Text("Check Logcat for [MVI_OBSERVER] Live Logs", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        }
    }
}
