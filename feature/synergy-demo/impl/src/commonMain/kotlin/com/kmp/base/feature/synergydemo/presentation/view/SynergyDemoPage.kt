package com.kmp.base.feature.synergydemo.presentation.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.mvi.CollectUiActions
import com.kmp.base.core.ui.sdui.SduiRenderer
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.feature.synergydemo.data.ParseResult
import com.kmp.base.feature.synergydemo.data.StormResult
import com.kmp.base.feature.synergydemo.presentation.SynergyDemoState
import com.kmp.base.feature.synergydemo.presentation.SynergyDemoViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SynergyDemoPage(viewModel: SynergyDemoViewModel) {
    CollectUiActions(viewModel)
    val state by viewModel.state.collectAsState()

    Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("Stress lab") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StormCard(state, viewModel::runRefreshStorm)
            SduiCard(state, viewModel::loadServerDrivenUi)
            ParseCard(state, viewModel::runParse)
        }
    }
}

@Composable
private fun LabCard(
    title: String,
    explanation: String,
    content: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(explanation, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.textTertiary)
            content()
        }
    }
}

@Composable
private fun StormCard(
    state: SynergyDemoState,
    onRun: () -> Unit,
) {
    LabCard(
        title = "Token refresh storm",
        explanation = "The demo server revokes the session, then ten calls leave at once. All ten get a " +
            "401; the client must refresh the token once and replay every call.",
    ) {
        Button(
            onClick = onRun,
            enabled = state.stormAvailable && !state.storming,
            modifier = Modifier.testTag("run_storm"),
        ) {
            Text(if (state.storming) "Running…" else "Revoke the session and send 10 calls")
        }
        if (!state.stormAvailable) {
            Text("Needs the demo build's fault injection.", style = MaterialTheme.typography.bodySmall)
        }
        state.storm?.let { StormSummary(it) }
    }
}

@Composable
private fun StormSummary(result: StormResult) {
    val contained = result.refreshes == 1 && result.succeeded == result.calls
    Text(
        "${result.unauthorized} × 401 → ${result.refreshes} refresh → ${result.succeeded}/${result.calls} succeeded " +
            "in ${result.durationMs} ms",
        style = MaterialTheme.typography.bodyMedium,
        color = if (contained) AppTheme.colors.utilityPositive else AppTheme.colors.utilityNegative,
    )
    Text("Counted from the network inspector's log.", style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun SduiCard(
    state: SynergyDemoState,
    onLoad: () -> Unit,
) {
    LabCard(
        title = "Server-driven UI",
        explanation = "Layout and copy come from GET /v1/sdui/home; the app only renders the tree. " +
            "The button's link is the server's too.",
    ) {
        val sdui = state.sdui
        if (sdui == null) {
            Button(onClick = onLoad, enabled = !state.sduiLoading) {
                Text(if (state.sduiLoading) "Loading…" else "Load from server")
            }
            if (state.sduiFailed) Text("The server did not answer.", color = AppTheme.colors.utilityNegative)
        } else {
            SduiRenderer(sdui)
        }
    }
}

@Composable
private fun ParseCard(
    state: SynergyDemoState,
    onRun: () -> Unit,
) {
    // Frames the UI drew while the parse ran: proof the main thread stayed free.
    var frames by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.parsing) {
        if (state.parsing) {
            frames = 0
            while (true) withFrameNanos { frames++ }
        }
    }
    LabCard(
        title = "Large parse off the main thread",
        explanation = "Decodes a 10,000-item JSON array on a background dispatcher while the UI keeps drawing.",
    ) {
        Button(onClick = onRun, enabled = !state.parsing) {
            Text(if (state.parsing) "Parsing…" else "Parse 10,000 quotes")
        }
        if (state.parsing) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.parse?.let { ParseSummary(it, frames) }
    }
}

@Composable
private fun ParseSummary(
    result: ParseResult,
    frames: Int,
) {
    Text(
        "${result.items} items, ${result.bytes / BYTES_PER_KB} KB decoded in ${result.durationMs} ms; " +
            "the UI drew $frames frames meanwhile.",
        style = MaterialTheme.typography.bodyMedium,
    )
}

private const val BYTES_PER_KB = 1024
