package com.kmp.base.feature.wallet.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.ui.testing.ScreenAccessibilityTest
import com.kmp.base.feature.wallet.data.QueuedTransfer
import com.kmp.base.feature.wallet.data.UnsentReason
import com.kmp.base.feature.wallet.data.UnsentTransfer
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the user is told about money that has, has not, or may have left. */
class TransferStatusTest(
    fontScale: Float,
) : ScreenAccessibilityTest(fontScale) {
    private val amount = Money(2_500, Currency.USD)
    private val waiting =
        QueuedTransfer("p1", "Ava Lindqvist", amount.minor, "USD", idempotencyKey = "k", confirmedAtMillis = 0)
    private val clicks = mutableListOf<String>()

    @Test
    fun everyReceiptNamesTheAmountAndThePayee() {
        assertAccessible("Ava Lindqvist") {
            Column {
                ReceiptStatus.entries.forEach { SentBanner(SentReceipt("Ava Lindqvist", amount, it)) }
            }
        }
        compose.onAllNodesWithText("$25.00", substring = true).assertCountEquals(ReceiptStatus.entries.size)
        compose.onAllNodesWithText("Ava Lindqvist", substring = true).assertCountEquals(ReceiptStatus.entries.size)
    }

    @Test
    fun aWaitingTransferCanBeCancelledOrSentNow() {
        assertAccessible("Ava Lindqvist") {
            Column {
                QueuedHeader(onSendNow = { clicks += "now" })
                QueuedRow(waiting, onCancel = { clicks += "cancel" })
            }
        }
        compose.onNodeWithText("Send now").performClick()
        compose.onNodeWithTag("queued_cancel").performClick()
        assertEquals(listOf("now", "cancel"), clicks)
    }

    @Test
    fun aTransferThatMayHaveBeenSentCannotBeCancelled() {
        assertAccessible("Ava Lindqvist") { QueuedRow(waiting.copy(maybeSent = true), onCancel = {}) }
        compose.onAllNodesWithTag("queued_cancel").assertCountEquals(0)
    }

    @Test
    fun aTransferThatWasGivenUpSaysWhyUntilDismissed() {
        assertAccessible("Ava Lindqvist") {
            Column {
                UnsentReason.entries.forEach { reason ->
                    UnsentRow(UnsentTransfer(waiting, reason), onDismiss = { clicks += reason.name })
                }
            }
        }
        val dismiss = compose.onAllNodesWithTag("unsent_dismiss")
        UnsentReason.entries.indices.forEach { dismiss[it].performClick() }
        assertEquals(UnsentReason.entries.map { it.name }, clicks)
    }
}
