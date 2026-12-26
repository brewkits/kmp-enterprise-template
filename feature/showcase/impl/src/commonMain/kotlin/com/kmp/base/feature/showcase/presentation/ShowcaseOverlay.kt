package com.kmp.base.feature.showcase.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import com.kmp.base.core.ui.util.exposeTestTags
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.core.network.showcase.ChaosController
import com.kmp.base.core.network.showcase.NetworkEvent
import com.kmp.base.feature.showcase.data.ProbeOutcome
import com.kmp.base.feature.showcase.data.ProbeResult
import kotlin.math.roundToInt

// A developer panel: English only, like the platform inspectors it imitates.

internal val Healthy = Color(0xFF16A34A)
internal val Warning = Color(0xFFD97706)
internal val Failure = Color(0xFFDC2626)
private const val LATENCY_STEP_MS = 250f

@Composable
fun BoxScope.ShowcaseOverlayContent(viewModel: ShowcaseViewModel) {
    val state by viewModel.state.collectAsState()
    var open by rememberSaveable { mutableStateOf(false) }
    var drag by remember { mutableStateOf(IntOffset.Zero) }

    val faultActive = !state.chaos.isCalm || state.breaker != CircuitBreaker.State.CLOSED
    val bubbleColor by animateColorAsState(
        if (faultActive) Failure else MaterialTheme.colorScheme.primary,
        label = "showcaseBubble",
    )
    FloatingActionButton(
        onClick = { open = true },
        containerColor = bubbleColor,
        contentColor = Color.White,
        shape = CircleShape,
        modifier = Modifier
            // Top end, beside Home's showcase bar: at the bottom end it sat over every list's
            // amount column. Still draggable anywhere.
            .align(Alignment.TopEnd)
            .statusBarsPadding()
            .padding(end = 12.dp, top = 4.dp)
            .offset { drag }
            .pointerInput(Unit) {
                detectDragGestures { change, amount ->
                    change.consume()
                    drag += IntOffset(amount.x.roundToInt(), amount.y.roundToInt())
                }
            }.size(44.dp)
            .testTag("showcase_bubble")
            .semantics { contentDescription = "Open the chaos panel and network inspector" },
    ) {
        Icon(Icons.Filled.Science, contentDescription = null)
    }

    if (open) ShowcaseSheet(state, viewModel, onDismiss = { open = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShowcaseSheet(
    state: ShowcaseState,
    viewModel: ShowcaseViewModel,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        val xrayTabs = listOf("Network", "MVI", "Security")
        val tabs = if (state.chaosAvailable) listOf("Chaos") + xrayTabs else xrayTabs
        var selected by remember { mutableIntStateOf(0) }
        // A sheet is its own window: its tags must be exposed again for UI tests.
        Column(Modifier.fillMaxWidth().exposeTestTags().padding(horizontal = 20.dp)) {
            Text("Under the hood", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Every reaction below is the production code path handling a real response.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            XRaySwitch(on = state.labels, onChange = viewModel::setLabels)
            BrandPicker(selectedId = state.brandId, onPick = viewModel::setBrand)
            Spacer(Modifier.height(8.dp))
        }
        PrimaryTabRow(selectedTabIndex = selected) {
            tabs.forEachIndexed { index, title ->
                Tab(selected = selected == index, onClick = { selected = index }, text = { Text(title) })
            }
        }
        Box(Modifier.fillMaxWidth().height(520.dp)) {
            when (tabs[selected]) {
                "Chaos" -> ChaosTab(state, viewModel)
                "Network" -> NetworkTab(state.events, onClear = viewModel::clearLog)
                "MVI" -> MviTab(viewModel.timeline, onClear = viewModel::clearTimeline)
                else -> SecurityTab(state, onRead = viewModel::readSecurityFacts)
            }
        }
    }
}

@Composable
private fun ChaosTab(
    state: ShowcaseState,
    viewModel: ShowcaseViewModel,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().exposeTestTags().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item { ProbeCard(state, onProbe = viewModel::runProbe) }
        item {
            FaultRow(
                icon = Icons.Filled.CloudOff,
                title = "Device offline",
                detail = "The connectivity plugin refuses the call before any socket work. A GET first " +
                    "waits 1.5 s for a network handoff; a write fails at once. Neither is retried.",
                checked = state.chaos.offline,
                onCheckedChange = viewModel::setOffline,
                tag = "chaos_offline",
            )
        }
        item {
            FaultRow(
                icon = Icons.Filled.Dns,
                title = "Server outage (503)",
                detail = "A GET is retried 3 times with exponential backoff (about 10 s per call). " +
                    "After 3 failed calls the circuit breaker opens and rejects calls locally for 15 s.",
                checked = state.chaos.serverErrors,
                onCheckedChange = viewModel::setServerErrors,
            )
        }
        item {
            ActionRow(
                icon = Icons.Filled.Key,
                title = "Expire the access token",
                detail = "The next call gets a 401. The auth plugin refreshes the token once and replays the request.",
                pending = state.chaos.expireNextToken,
                onClick = viewModel::expireNextToken,
                action = "Expire",
            )
        }
        item {
            ActionRow(
                icon = Icons.Filled.GppBad,
                title = "Tamper with the next request",
                detail = "One byte of the next call changes after it was signed, as a man-in-the-middle " +
                    "would. The server recomputes the HMAC and answers 403; nothing is retried.",
                pending = state.chaos.tamperNextRequest,
                onClick = viewModel::tamperNextRequest,
                action = "Tamper",
            )
        }
        item { LatencyRow(state.chaos.extraLatencyMs, viewModel::setExtraLatency) }
        item {
            Text("Remote config", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Values the demo server serves at /v1/config. The app fetches them again as soon as one changes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            FaultRow(
                icon = Icons.Filled.Block,
                title = "Pause transfers (kill switch)",
                detail = "transfers_enabled = false. The Send button greys out with a notice, and the " +
                    "server refuses any transfer with 423 whatever the app believes.",
                checked = state.transfersPaused,
                onCheckedChange = viewModel::setTransfersPaused,
                tag = "config_pause_transfers",
            )
        }
        item {
            FaultRow(
                icon = Icons.Filled.SystemUpdate,
                title = "Require a newer app version",
                detail = "min_app_version_code above this build. The app blocks itself behind a " +
                    "force-update dialog. Restart the demo to clear it.",
                checked = state.updateRequired,
                onCheckedChange = viewModel::setUpdateRequired,
                tag = "config_force_update",
            )
        }
        item {
            TextButton(onClick = viewModel::resetAll, modifier = Modifier.fillMaxWidth()) {
                Text("Reset all faults, remote config and the circuit breaker")
            }
        }
    }
}

@Composable
private fun ProbeCard(
    state: ShowcaseState,
    onProbe: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Circuit breaker", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                StatusPill(state.breaker.name, breakerColor(state.breaker))
            }
            Text(
                probeSummary(state.lastProbe),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("showcase_probe_result"),
            )
            Button(
                onClick = onProbe,
                enabled = !state.probing,
                modifier = Modifier.fillMaxWidth().testTag("showcase_probe"),
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (state.probing) "Calling…" else "Send a test request")
            }
            Text(
                "GET /v1/showcase/ping through the app's own client and a circuit breaker",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// Six plain values describe one row; a holder type would only rename them.
@Suppress("LongParameterList")
@Composable
private fun FaultRow(
    icon: ImageVector,
    title: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String? = null,
) {
    // The whole row toggles (one target, read as "title, switch, on/off"); the Switch only shows it.
    Row(
        modifier = Modifier
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FaultIcon(icon, active = checked)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

// Six plain values describe one row; a holder type would only rename them.
@Suppress("LongParameterList")
@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    detail: String,
    pending: Boolean,
    onClick: () -> Unit,
    action: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FaultIcon(icon, active = pending)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onClick, enabled = !pending) { Text(if (pending) "Armed" else action) }
    }
}

@Composable
private fun LatencyRow(
    latencyMs: Long,
    onChange: (Long) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FaultIcon(Icons.Filled.HourglassBottom, active = latencyMs > 0)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("Slow network: +$latencyMs ms", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = latencyMs.toFloat(),
                onValueChange = { onChange(((it / LATENCY_STEP_MS).roundToInt() * LATENCY_STEP_MS).toLong()) },
                valueRange = 0f..(ChaosController.MAX_LATENCY_MS / 2).toFloat(),
            )
        }
    }
}

@Composable
private fun FaultIcon(
    icon: ImageVector,
    active: Boolean,
) {
    val tint = if (active) Failure else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(40.dp).background(tint.copy(alpha = 0.12f), CircleShape),
    ) {
        Icon(icon, contentDescription = null, tint = tint)
    }
}

private fun breakerColor(state: CircuitBreaker.State): Color =
    when (state) {
        CircuitBreaker.State.CLOSED -> Healthy
        CircuitBreaker.State.HALF_OPEN -> Warning
        CircuitBreaker.State.OPEN -> Failure
    }

internal fun probeSummary(result: ProbeResult?): String =
    when (result?.outcome) {
        null -> {
            "Send a request, then switch a fault on and send another."
        }

        ProbeOutcome.SUCCESS -> {
            "✓ 200 OK in ${result.durationMs} ms"
        }

        ProbeOutcome.OFFLINE -> {
            "✕ Refused offline in ${result.durationMs} ms: the request never left the device"
        }

        ProbeOutcome.SERVER_ERROR -> {
            "✕ ${result.httpStatus} after the client's retries (${result.durationMs} ms). Check the Network tab."
        }

        ProbeOutcome.CIRCUIT_OPEN -> {
            "⛔ Rejected by the open circuit in ${result.durationMs} ms: the server was spared"
        }

        ProbeOutcome.OTHER_ERROR -> {
            "✕ Failed (${result.httpStatus ?: "no status"}) in ${result.durationMs} ms"
        }
    }
