package com.kmp.base.push

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.notifications_allow
import com.kmp.base.core.ui.notifications_body
import com.kmp.base.core.ui.notifications_later
import com.kmp.base.core.ui.notifications_title
import org.jetbrains.compose.resources.stringResource

/** Says what notifications are for before the system asks, which it does only once. */
@Composable
fun NotificationRationale(onAnswer: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { onAnswer(false) },
        title = { Text(stringResource(Res.string.notifications_title)) },
        text = { Text(stringResource(Res.string.notifications_body)) },
        confirmButton = {
            TextButton(onClick = { onAnswer(true) }) { Text(stringResource(Res.string.notifications_allow)) }
        },
        dismissButton = {
            TextButton(onClick = { onAnswer(false) }) { Text(stringResource(Res.string.notifications_later)) }
        },
    )
}
