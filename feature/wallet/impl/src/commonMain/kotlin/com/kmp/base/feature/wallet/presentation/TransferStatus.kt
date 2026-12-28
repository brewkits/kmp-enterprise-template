package com.kmp.base.feature.wallet.presentation

import com.kmp.base.core.ui.component.SideBySide
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.Res
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.kmp.base.core.ui.action_cancel
import com.kmp.base.core.ui.action_ok
import com.kmp.base.core.ui.wallet_queued_cancelled
import com.kmp.base.core.ui.wallet_queued_checking
import com.kmp.base.core.ui.wallet_queued_declined
import com.kmp.base.core.ui.wallet_queued_expired
import com.kmp.base.core.ui.wallet_queued_refused
import androidx.compose.ui.platform.testTag
import com.kmp.base.core.ui.wallet_queued_receipt
import com.kmp.base.core.ui.wallet_queued_send_now
import com.kmp.base.core.ui.wallet_queued_sent
import com.kmp.base.core.ui.wallet_queued_title
import com.kmp.base.core.ui.wallet_queued_waiting
import com.kmp.base.feature.wallet.data.QueuedTransfer
import com.kmp.base.feature.wallet.data.UnsentReason
import com.kmp.base.feature.wallet.data.UnsentTransfer
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.wallet_sent_receipt
import org.jetbrains.compose.resources.stringResource

// The Wallet screen's transfer outcome banner and its "Waiting to send" section.

@Composable
internal fun SentBanner(receipt: SentReceipt) {
    val colors = AppTheme.colors
    val amount = receipt.amount.format()
    val banner = when (receipt.status) {
        ReceiptStatus.SENT -> Banner(
            Icons.Filled.CheckCircle,
            colors.utilityPositive,
            colors.utilityPositiveBackground,
            stringResource(Res.string.wallet_sent_receipt, amount, receipt.payeeName),
        )

        ReceiptStatus.SENT_LATER -> Banner(
            Icons.Filled.CheckCircle,
            colors.utilityPositive,
            colors.utilityPositiveBackground,
            stringResource(Res.string.wallet_queued_sent, amount, receipt.payeeName),
        )

        ReceiptStatus.QUEUED -> Banner(
            Icons.Filled.Schedule,
            colors.primary,
            colors.primary.copy(alpha = 0.10f),
            stringResource(Res.string.wallet_queued_receipt, amount, receipt.payeeName),
        )

        ReceiptStatus.CANCELLED -> Banner(
            Icons.Filled.CheckCircle,
            colors.primary,
            colors.primary.copy(alpha = 0.10f),
            stringResource(Res.string.wallet_queued_cancelled, amount, receipt.payeeName),
        )
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(banner.background)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(banner.icon, contentDescription = null, tint = banner.tint)
        Spacer(Modifier.width(10.dp))
        Text(banner.text, style = AppTheme.typography.body)
    }
}

private data class Banner(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val tint: androidx.compose.ui.graphics.Color,
    val background: androidx.compose.ui.graphics.Color,
    val text: String,
)

@Composable
internal fun QueuedHeader(onSendNow: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.wallet_queued_title),
            style = AppTheme.typography.bodyBold,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onSendNow) { Text(stringResource(Res.string.wallet_queued_send_now)) }
    }
}

@Composable
internal fun QueuedRow(
    transfer: QueuedTransfer,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val amount = "-" + transfer.amount.format()
    val status = stringResource(
        if (transfer.maybeSent) Res.string.wallet_queued_checking else Res.string.wallet_queued_waiting,
    )
    SideBySide(
        modifier = modifier.fillMaxWidth(),
        start = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { contentDescription = "${transfer.payeeName}, $amount, $status" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier.size(42.dp).background(AppTheme.colors.primary.copy(alpha = 0.10f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = AppTheme.colors.primary)
                }
                SideBySide(
                    modifier = Modifier.weight(1f),
                    start = {
                        Text(transfer.payeeName, style = AppTheme.typography.bodyBold)
                        Text(status, style = AppTheme.typography.footnote, color = AppTheme.colors.textSecondary)
                    },
                    end = { Text(amount, style = AppTheme.typography.bodyBold, color = AppTheme.colors.textSecondary) },
                )
            }
        },
        end = {
            // Once it may have been sent there is nothing left to cancel, only an answer to wait for.
            if (!transfer.maybeSent) {
                TextButton(onClick = onCancel, modifier = Modifier.testTag("queued_cancel")) {
                    Text(stringResource(Res.string.action_cancel))
                }
            }
        },
    )
}

/** A queued transfer that was given up, and why, until the user dismisses it. */
@Composable
internal fun UnsentRow(
    unsent: UnsentTransfer,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = when (unsent.reason) {
        UnsentReason.INSUFFICIENT_FUNDS -> Res.string.wallet_queued_declined
        UnsentReason.REFUSED -> Res.string.wallet_queued_refused
        UnsentReason.EXPIRED -> Res.string.wallet_queued_expired
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppTheme.colors.utilityNegative.copy(alpha = 0.10f))
            .padding(start = 14.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = AppTheme.colors.utilityNegative)
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(message, unsent.transfer.amount.format(), unsent.transfer.payeeName),
            style = AppTheme.typography.body,
            modifier = Modifier.weight(1f).padding(vertical = 10.dp),
        )
        TextButton(onClick = onDismiss, modifier = Modifier.testTag("unsent_dismiss")) {
            Text(stringResource(Res.string.action_ok))
        }
    }
}
