package com.kmp.base.feature.wallet.presentation

import com.kmp.base.core.ui.component.SideBySide
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.feature.wallet.data.Transaction
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

@Composable
internal fun TransactionRow(
    transaction: Transaction,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val amount = signedAmount(transaction)
    val time = transaction.time.toLocalDateTime(TimeZoneContext.System.currentTimeZone())
    val clock = "${time.hour.twoDigits()}:${time.minute.twoDigits()}"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = "${transaction.title}, $amount, $clock" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(42.dp).background(AppTheme.colors.primary.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(categoryIcon(transaction.category), contentDescription = null, tint = AppTheme.colors.primary)
        }
        SideBySide(
            modifier = Modifier.weight(1f),
            start = {
                Text(
                    transaction.title,
                    style = AppTheme.typography.bodyBold,
                )
                Text(
                    listOfNotNull(clock, transaction.note).joinToString(" · "),
                    style = AppTheme.typography.caption,
                    color = colors.textTertiary,
                )
            },
            end = {
                Text(
                    amount,
                    style = AppTheme.typography.bodyBold,
                    fontWeight = FontWeight.SemiBold,
                    color = if (transaction.amount.isPositive) colors.utilityPositive else colors.textPrimary,
                )
            },
        )
    }
}

internal fun signedAmount(transaction: Transaction): String {
    val formatted = transaction.amount.format()
    return if (transaction.amount.isPositive) "+$formatted" else formatted
}

private fun Int.twoDigits(): String = toString().padStart(2, '0')

private fun categoryIcon(category: String): ImageVector =
    when (category) {
        "GROCERIES" -> Icons.Filled.ShoppingCart
        "TRANSPORT" -> Icons.Filled.DirectionsCar
        "INCOME" -> Icons.Filled.Payments
        "BILLS" -> Icons.Filled.Bolt
        "TRANSFER" -> Icons.Filled.SwapHoriz
        "DINING" -> Icons.Filled.Restaurant
        "TRAVEL" -> Icons.Filled.Flight
        "SUBSCRIPTION" -> Icons.Filled.Autorenew
        "HEALTH" -> Icons.Filled.LocalPharmacy
        else -> Icons.AutoMirrored.Filled.ReceiptLong
    }
