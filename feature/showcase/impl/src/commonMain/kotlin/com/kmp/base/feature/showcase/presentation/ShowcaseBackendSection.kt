package com.kmp.base.feature.showcase.presentation

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight

/** What the backend can change from afar: a push to this device, and its remote config. */
internal fun LazyListScope.backendSection(
    state: ShowcaseState,
    viewModel: ShowcaseViewModel,
) {
    item {
        ActionRow(
            icon = Icons.Filled.NotificationsActive,
            title = "Send a test push",
            detail = when (state.lastPushDelivered) {
                false -> {
                    "Not shown: pushes are dropped while signed out, so a stranger sees nothing."
                }

                else -> {
                    "In 3 s, \"Money received\" arrives through the same handler as a real push. " +
                        "Needs notifications allowed. Tap it to open the Wallet."
                }
            },
            pending = state.pushPending,
            onClick = viewModel::sendTestPush,
            action = "Send",
        )
    }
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
            icon = Icons.Filled.Schedule,
            title = "Keep offline transfers",
            detail = "offline_transfers = true. A transfer confirmed offline waits in the encrypted " +
                "outbox and is sent later. Off by default: the backend must remember its keys.",
            checked = state.offlineTransfers,
            onCheckedChange = viewModel::setOfflineTransfers,
            tag = "config_offline_transfers",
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
}
