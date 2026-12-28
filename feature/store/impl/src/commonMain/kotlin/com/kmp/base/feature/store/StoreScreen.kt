package com.kmp.base.feature.store

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.store_no_permissions
import com.kmp.base.core.ui.store_open
import com.kmp.base.core.ui.permission_camera
import com.kmp.base.core.ui.permission_contacts
import com.kmp.base.core.ui.permission_location
import com.kmp.base.core.ui.store_permissions
import com.kmp.base.core.ui.store_refused
import com.kmp.base.core.ui.store_subtitle
import com.kmp.base.core.ui.store_title
import com.kmp.base.core.ui.store_unverified
import com.kmp.base.core.ui.store_verified
import com.kmp.base.core.ui.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun StoreScreen(viewModel: StoreViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(AppTheme.colors.backgroundPrimary),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(stringResource(Res.string.store_title), style = AppTheme.typography.h2, fontWeight = FontWeight.Bold)
            Text(
                stringResource(Res.string.store_subtitle, AppTheme.brand.name),
                style = AppTheme.typography.body,
                color = AppTheme.colors.textTertiary,
            )
        }
        if (state.loading) {
            item { Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() } }
        }
        items(state.entries, key = { it.manifest.id }) { entry ->
            StoreCard(
                modifier = Modifier.animateItem(),
                entry = entry,
                opening = state.opening == entry.manifest.id,
                refused = state.refused == entry.manifest.id,
                onOpen = { viewModel.open(entry.manifest.id) },
            )
        }
    }
}

@Composable
private fun StoreCard(
    modifier: Modifier,
    entry: StoreEntry,
    opening: Boolean,
    refused: Boolean,
    onOpen: () -> Unit,
) {
    val colors = AppTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.backgroundSecondary)
            .padding(18.dp)
            .testTag("store_${entry.manifest.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Apps, contentDescription = null, tint = AppTheme.colors.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(entry.manifest.name, style = AppTheme.typography.bodyBold)
                Text("v${entry.manifest.version}", style = AppTheme.typography.caption, color = colors.textTertiary)
            }
            Button(onClick = onOpen, enabled = !opening, modifier = Modifier.testTag("open_${entry.manifest.id}")) {
                Text(stringResource(Res.string.store_open))
            }
        }
        SignatureBadge(entry.verified)
        Text(permissionsText(entry.manifest.requiredPermissions), style = AppTheme.typography.caption)
        if (refused) {
            Text(
                stringResource(Res.string.store_refused),
                color = colors.utilityNegative,
                style = AppTheme.typography.caption,
            )
        }
    }
}

@Composable
private fun SignatureBadge(verified: Boolean) {
    val colors = AppTheme.colors
    val tint = if (verified) colors.utilityPositive else colors.utilityNegative
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            if (verified) Icons.Filled.VerifiedUser else Icons.Filled.GppBad,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            stringResource(if (verified) Res.string.store_verified else Res.string.store_unverified),
            color = tint,
            style = AppTheme.typography.smallBold,
        )
    }
}

@Composable
private fun permissionsText(permissions: List<String>): String =
    if (permissions.isEmpty()) {
        stringResource(Res.string.store_no_permissions)
    } else {
        stringResource(Res.string.store_permissions, permissions.map { permissionLabel(it) }.joinToString())
    }

/** What a permission means to the person granting it; an unknown one keeps its own name. */
@Composable
private fun permissionLabel(permission: String): String =
    when (permission.substringAfterLast('.')) {
        "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION" -> stringResource(Res.string.permission_location)
        "CAMERA" -> stringResource(Res.string.permission_camera)
        "READ_CONTACTS" -> stringResource(Res.string.permission_contacts)
        else -> permission.substringAfterLast('.')
    }
