package com.kmp.base.debug

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.feature.FeatureVariant
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugFeatureDashboard(
    onBack: () -> Unit,
    viewModel: DebugFeatureViewModel = koinViewModel(),
    performanceMonitor: com.kmp.base.core.telemetry.PerformanceMonitor = koinInject(),
) {
    val state by viewModel.state.collectAsState()
    val fps by performanceMonitor.averageFps.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Feature Flags") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { viewModel.clearAll() }) {
                        Text("Reset All")
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Column(
                Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = androidx.compose.foundation.layout
                    .PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    PerformanceCard(fps)
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                }
                item {
                    Text(
                        text = "Feature Toggles",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                item {
                    Text(
                        text = "Tap a toggle to override. Changes persist across restarts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(state.rows, key = { it.feature.key }) { row ->
                    FeatureFlagRow(
                        row = row,
                        onToggleBool = { viewModel.toggleBool(row.feature, it) },
                        onClearOverride = { viewModel.clearOverride(row.feature) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PerformanceCard(fps: Double) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Real-time Metrics", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Average FPS", style = MaterialTheme.typography.bodyMedium)
                val color by animateColorAsState(
                    targetValue = if (fps > 55) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    animationSpec = tween(400)
                )
                Text(
                    text = "${fps.toInt()} FPS",
                    style = MaterialTheme.typography.bodyMedium,
                    color = color,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun FeatureFlagRow(
    row: FeatureRow,
    onToggleBool: (Boolean) -> Unit,
    onClearOverride: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = row.feature.name,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (row.hasOverride) {
                            Badge { Text("OVERRIDDEN") }
                        }
                    }
                    Text(
                        text = row.feature.key,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val isDefaultBool = row.feature.defaultBool != null
                val noStringOrLong = row.feature.defaultString == null && row.feature.defaultLong == null
                val showBoolToggle = isDefaultBool || noStringOrLong
                if (showBoolToggle) {
                    Switch(
                        checked = row.resolvedBool,
                        onCheckedChange = onToggleBool,
                        modifier = Modifier.semantics { contentDescription = row.feature.name },
                    )
                }
            }

            if (row.feature.defaultString != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "value: \"${row.resolvedString}\"",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (row.feature.defaultLong != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "value: ${row.resolvedLong}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceBadge(row.source)

                if (row.hasOverride) {
                    IconButton(onClick = onClearOverride) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Reset override",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceBadge(source: FeatureVariant.Source) {
    val (label, color) = when (source) {
        FeatureVariant.Source.REMOTE -> "REMOTE" to MaterialTheme.colorScheme.primary
        FeatureVariant.Source.LOCAL_OVERRIDE -> "OVERRIDE" to MaterialTheme.colorScheme.tertiary
        FeatureVariant.Source.DEFAULT -> "DEFAULT" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
    )
}
