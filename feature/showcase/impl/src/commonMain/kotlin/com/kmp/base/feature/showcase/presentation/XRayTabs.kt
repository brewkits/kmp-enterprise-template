package com.kmp.base.feature.showcase.presentation

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.common.mvi.MviEvent
import com.kmp.base.core.ui.components.BrandMark
import com.kmp.base.core.ui.theme.Brands
import com.kmp.base.core.common.mvi.MviEventKind
import com.kmp.base.feature.showcase.api.SecurityFact
import com.kmp.base.feature.showcase.api.SecurityStatus
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun XRaySwitch(
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .testTag("xray_labels"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("X-ray labels", style = MaterialTheme.typography.titleSmall)
            Text(
                "Outline every screen with the Gradle module that draws it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = on, onCheckedChange = null)
    }
}

@Composable
internal fun BrandPicker(
    selectedId: String?,
    onPick: (String?) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text("White-label brand", style = MaterialTheme.typography.titleSmall)
        Text(
            "Restyles the app's own screens. Launcher name, icon and splash are chosen at build time.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            Brands.all.forEach { brand ->
                val selected = (selectedId ?: Brands.Tessly.id) == brand.id
                FilterChip(
                    selected = selected,
                    onClick = { onPick(brand.id.takeUnless { it == Brands.Tessly.id }) },
                    label = { Text(brand.name) },
                    leadingIcon = { BrandMark(size = 18.dp, brand = brand) },
                    modifier = Modifier.testTag("brand_${brand.id}"),
                )
            }
        }
    }
}

@Composable
internal fun MviTab(
    timeline: StateFlow<List<MviEvent>>,
    onClear: () -> Unit,
) {
    val events by timeline.collectAsState()
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Every view model's lifecycle as GlobalMviObserver sees it. Only type names: " +
                    "state and effect contents never leave the view model.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClear) { Text("Clear") }
        }
        if (events.isEmpty()) {
            EmptyNote("Nothing yet. Use the app: every state change shows up here.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(events, key = { it.sequence }) { MviEventRow(it) }
            }
        }
    }
}

@Composable
private fun MviEventRow(event: MviEvent) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(kindColor(event.kind), CircleShape))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(event.viewModel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                listOfNotNull(event.kind.name.lowercase(), event.detail.ifEmpty { null }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (event.count > 1) {
            Text("×${event.count}", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
internal fun SecurityTab(
    state: ShowcaseState,
    onRead: () -> Unit,
) {
    // Read afresh each time the tab opens: the shield and the stored keys can change.
    LaunchedEffect(Unit) { onRead() }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Asked of the running app, not taken from its configuration. Each line names the call it came from.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRead, enabled = !state.readingFacts) { Text("Re-read") }
        }
        val facts = state.securityFacts
        when {
            facts == null -> {
                Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() }
            }

            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(facts, key = { it.title }) { SecurityFactRow(it) }
                }
            }
        }
    }
}

@Composable
private fun SecurityFactRow(fact: SecurityFact) {
    Row {
        Box(Modifier.padding(top = 6.dp).size(8.dp).background(statusColor(fact.status), CircleShape))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    fact.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    statusLabel(fact.status),
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor(fact.status),
                )
            }
            Text(fact.value, style = MaterialTheme.typography.bodySmall)
            Text(
                fact.source,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    Text(
        text,
        modifier = Modifier.padding(vertical = 24.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val Green = Color(0xFF2E7D32)
private val Blue = Color(0xFF1565C0)
private val Purple = Color(0xFF6A1B9A)
private val Red = Color(0xFFC62828)
private val Grey = Color(0xFF757575)
private val LightGrey = Color(0xFF9E9E9E)
private val Orange = Color(0xFFEF6C00)

private fun kindColor(kind: MviEventKind): Color =
    when (kind) {
        MviEventKind.CREATED -> Green
        MviEventKind.STATE -> Blue
        MviEventKind.EFFECT -> Purple
        MviEventKind.ERROR -> Red
        MviEventKind.CLEARED -> Grey
    }

internal fun statusLabel(status: SecurityStatus): String =
    when (status) {
        SecurityStatus.ACTIVE -> "ACTIVE"
        SecurityStatus.OFF_IN_THIS_BUILD -> "OFF IN THIS BUILD"
        SecurityStatus.WEAK -> "WEAK HERE"
        SecurityStatus.UNKNOWN -> "UNKNOWN"
    }

private fun statusColor(status: SecurityStatus): Color =
    when (status) {
        SecurityStatus.ACTIVE -> Green
        SecurityStatus.OFF_IN_THIS_BUILD -> Grey
        SecurityStatus.WEAK -> Orange
        SecurityStatus.UNKNOWN -> LightGrey
    }
