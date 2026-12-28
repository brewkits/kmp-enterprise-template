package com.kmp.base.core.ui.component

import com.kmp.base.core.ui.a11y_unread
import com.kmp.base.core.ui.Res
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * Design-system badge — overlays a count indicator on a content slot (typically an icon).
 *
 * - count = 0: badge hidden
 * - count 1–99: shows the number
 * - count > 99: shows "99+"
 *
 * Usage:
 * ```kotlin
 * AppBadge(count = unreadCount) {
 *     Icon(Icons.Default.Notifications, contentDescription = "Notifications")
 * }
 * ```
 */
@Composable
fun AppBadge(
    count: Int,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    BadgedBox(
        badge = {
            if (count > 0) {
                val label = if (count > 99) "99+" else count.toString()
                val unread = stringResource(Res.string.a11y_unread, label)
                Badge(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    modifier = if (contentDescription != null) {
                        Modifier.semantics { this.contentDescription = "$contentDescription, $unread" }
                    } else {
                        Modifier
                    },
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        modifier = modifier,
        content = content,
    )
}
