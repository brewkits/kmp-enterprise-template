package com.kmp.base.feature.wallet.presentation

import com.kmp.base.core.ui.util.IgnoreCoveredTouches
import com.kmp.base.core.ui.component.ButtonSpinner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.send_error_paused
import com.kmp.base.core.ui.send_error_rejected
import com.kmp.base.core.ui.send_review_to
import com.kmp.base.core.ui.send_review_title
import com.kmp.base.core.ui.send_review_hint
import com.kmp.base.core.ui.send_error_not_authorized
import com.kmp.base.core.ui.send_edit
import com.kmp.base.core.ui.send_confirm
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.ui.action_retry
import com.kmp.base.core.ui.send_payees_failed
import com.kmp.base.core.ui.send_amount
import com.kmp.base.core.ui.send_error_failed
import com.kmp.base.core.ui.send_error_funds
import com.kmp.base.core.ui.send_error_invalid
import com.kmp.base.core.ui.send_error_offline
import com.kmp.base.core.ui.send_note
import com.kmp.base.core.ui.send_title
import com.kmp.base.core.ui.send_to
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.util.exposeTestTags
import com.kmp.base.core.ui.wallet_send
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SendSheet(
    form: SendState,
    viewModel: WalletViewModel,
) {
    ModalBottomSheet(
        onDismissRequest = viewModel::dismissSend,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        IgnoreCoveredTouches()
        Column(
            // The sheet is a window of its own: its test tags need exposing again for Maestro.
            Modifier.fillMaxWidth().exposeTestTags().padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val reviewing = form.reviewing
            if (reviewing != null) {
                ReviewStep(form, reviewing, viewModel)
            } else {
                EditStep(form, viewModel)
            }
        }
    }
}

/** The form: payee, amount, currency, note. */
@Composable
private fun EditStep(
    form: SendState,
    viewModel: WalletViewModel,
) {
    Text(stringResource(Res.string.send_title), style = AppTheme.typography.h2, fontWeight = FontWeight.Bold)
    Text(stringResource(Res.string.send_to), style = AppTheme.typography.bodyBold)
    when {
        form.payeesLoading && form.payees.isEmpty() -> {
            CircularProgressIndicator(Modifier.size(24.dp))
        }

        form.payeesFailed -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.send_payees_failed),
                    color = AppTheme.colors.utilityNegative,
                    style = AppTheme.typography.body,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = viewModel::loadPayees) { Text(stringResource(Res.string.action_retry)) }
            }
        }

        else -> {
            PayeeRow(form, onSelect = viewModel::selectPayee)
        }
    }
    AmountRow(form, viewModel)
    OutlinedTextField(
        value = form.note,
        onValueChange = viewModel::setNote,
        label = { Text(stringResource(Res.string.send_note)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    form.error?.let { error ->
        Text(
            stringResource(error.message(), form.currency.code),
            color = AppTheme.colors.utilityNegative,
            style = AppTheme.typography.body,
        )
    }
    Button(
        onClick = viewModel::submit,
        enabled = form.canSubmit,
        modifier = Modifier.fillMaxWidth().testTag("send_submit"),
    ) {
        if (form.submitting) {
            ButtonSpinner(color = AppTheme.colors.primary)
        } else {
            Text(stringResource(Res.string.wallet_send), fontWeight = FontWeight.Bold)
        }
    }
}

/** What will be sent, exactly, before anything is: then a step-up check on Confirm. */
@Composable
private fun ReviewStep(
    form: SendState,
    amount: Money,
    viewModel: WalletViewModel,
) {
    Text(stringResource(Res.string.send_review_title), style = AppTheme.typography.h2, fontWeight = FontWeight.Bold)
    Text(
        amount.format(),
        style = AppTheme.typography.h1,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.testTag("send_review_amount"),
    )
    Text(stringResource(Res.string.send_review_to, form.payeeName), style = AppTheme.typography.bodyBold)
    form.note.takeIf { it.isNotBlank() }?.let { Text(it, style = AppTheme.typography.body) }
    Text(
        stringResource(Res.string.send_review_hint),
        style = AppTheme.typography.footnote,
        color = AppTheme.colors.textSecondary,
    )
    form.error?.let { error ->
        Text(
            stringResource(error.message(), form.currency.code),
            color = AppTheme.colors.utilityNegative,
            style = AppTheme.typography.body,
        )
    }
    Button(
        onClick = viewModel::confirmSend,
        enabled = !form.submitting,
        modifier = Modifier.fillMaxWidth().testTag("send_confirm"),
    ) {
        if (form.submitting) {
            ButtonSpinner(color = AppTheme.colors.primary)
        } else {
            Text(stringResource(Res.string.send_confirm), fontWeight = FontWeight.Bold)
        }
    }
    TextButton(
        onClick = viewModel::editTransfer,
        enabled = !form.submitting,
        modifier = Modifier.fillMaxWidth().testTag("send_edit"),
    ) { Text(stringResource(Res.string.send_edit)) }
}

@Composable
private fun PayeeRow(
    form: SendState,
    onSelect: (String) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(form.payees, key = { it.id }) { payee ->
            FilterChip(
                selected = form.payeeId == payee.id,
                onClick = { onSelect(payee.id) },
                label = { Text(payee.name) },
                modifier = Modifier.testTag("payee_${payee.id}"),
            )
        }
    }
}

@Composable
private fun AmountRow(
    form: SendState,
    viewModel: WalletViewModel,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = form.amountText,
            onValueChange = viewModel::setAmount,
            label = { Text(stringResource(Res.string.send_amount)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("send_amount"),
        )
        form.currencies.forEach { currency ->
            FilterChip(
                selected = form.currency == currency,
                onClick = { viewModel.setCurrency(currency) },
                label = { Text(currency.code) },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

private fun SendError.message(): StringResource =
    when (this) {
        SendError.INVALID_AMOUNT -> Res.string.send_error_invalid
        SendError.OFFLINE -> Res.string.send_error_offline
        SendError.INSUFFICIENT_FUNDS -> Res.string.send_error_funds
        SendError.REJECTED -> Res.string.send_error_rejected
        SendError.FAILED -> Res.string.send_error_failed
        SendError.PAUSED -> Res.string.send_error_paused
        SendError.NOT_AUTHORIZED -> Res.string.send_error_not_authorized
    }
