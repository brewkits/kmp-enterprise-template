package com.kmp.base.feature.settings.presentation

import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.theme.AppTheme

@Composable
internal fun SettingSection(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = AppTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
            fontWeight = FontWeight.Bold
        )
        content()
    }
}

@Composable
internal fun SettingItem(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = SettingRow(icon, title, Modifier.clickable(enabled, role = Role.Button, onClick = onClick)) {
    if (trailingText != null) {
        Text(
            text = trailingText,
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.primary
        )
    } else {
        Icon(
            imageVector = Icons.Default.KeyboardArrowRight,
            contentDescription = null,
            tint = AppTheme.colors.textSecondary
        )
    }
}

/** The whole row is the switch, so a screen reader says what it turns on or off. */
@Composable
internal fun SettingItem(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) = SettingRow(
    icon,
    title,
    modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
) {
    Switch(checked = checked, onCheckedChange = null)
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier,
    trailing: @Composable () -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = colors.textPrimary
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}
