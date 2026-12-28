package com.kmp.base.core.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Design-system filter chip — use in search/filter bars to represent active criteria.
 *
 * @param label Text displayed inside the chip.
 * @param selected Whether the chip is currently active/selected.
 * @param onToggle Called when user taps the chip to toggle its state.
 * @param contentDescription Accessibility label; defaults to "$label, filter".
 */
@Composable
fun AppFilterChip(
    label: String,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "$label, filter",
) {
    FilterChip(
        selected = selected,
        onClick = onToggle,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = modifier.semantics {
            this.contentDescription = contentDescription
        },
    )
}

/**
 * Design-system input chip — represents a user-entered value (e.g. email recipient, tag).
 * Shows a remove icon; tapping the chip removes it.
 *
 * @param label Value the chip represents.
 * @param onRemove Called when the user taps the chip.
 * @param contentDescription Accessibility label; defaults to "Remove $label".
 */
@Composable
fun AppInputChip(
    label: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Remove $label",
) {
    InputChip(
        selected = false,
        onClick = onRemove,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        trailingIcon = {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(InputChipDefaults.AvatarSize)
                    .semantics { this.contentDescription = contentDescription },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        modifier = modifier,
    )
}
