package com.kmp.base.feature.authotp.presentation

import com.kmp.base.core.ui.Res
import org.jetbrains.compose.resources.stringResource
import com.kmp.base.core.ui.otp_title
import com.kmp.base.core.ui.otp_code_label
import com.kmp.base.core.ui.otp_verify
import com.kmp.base.core.ui.otp_resend
import com.kmp.base.core.ui.otp_resend_in
import com.kmp.base.core.ui.otp_sent_sms
import com.kmp.base.core.ui.otp_enter_totp
import com.kmp.base.core.ui.otp_enter_code
import com.kmp.base.core.ui.mvi.collectAsEffect
import com.kmp.base.core.ui.mvi.CollectUiActions
import com.kmp.base.core.ui.i18n.localizedMessage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.component.PrimaryButton
import com.kmp.base.feature.authotp.api.OtpMethod

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtpPage(
    viewModel: OtpViewModel,
    onVerified: () -> Unit,
) {
    CollectUiActions(viewModel)
    viewModel.sideEffect.collectAsEffect { effect ->
        when (effect) {
            OtpSideEffect.VerifySuccess -> onVerified()
            else -> Unit
        }
    }

    val uiState: State<OtpState> = viewModel.state.collectAsState()
    val code = uiState.value.code
    val codeErrorKey = uiState.value.codeError?.messageKey
    val isLoading = uiState.value.isLoading
    val isResendEnabled = uiState.value.isResendEnabled
    val resendCountdownSec = uiState.value.resendCountdownSec
    val session = uiState.value.otpSession

    val methodLabel = when (val m = session?.method) {
        is OtpMethod.Sms -> stringResource(Res.string.otp_sent_sms, m.maskedPhone)
        OtpMethod.Totp -> stringResource(Res.string.otp_enter_totp)
        null -> stringResource(Res.string.otp_enter_code)
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(Res.string.otp_title)) })
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = methodLabel,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(32.dp))

            OutlinedTextField(
                value = code,
                onValueChange = viewModel::onCodeChanged,
                label = { Text(stringResource(Res.string.otp_code_label)) },
                placeholder = { Text("000000") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                isError = codeErrorKey != null,
                supportingText = if (codeErrorKey != null) {
                    @Composable {
                        Text(localizedMessage(codeErrorKey), color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    null
                },
            )

            Spacer(Modifier.height(24.dp))

            PrimaryButton(
                title = stringResource(Res.string.otp_verify),
                onClicked = viewModel::onVerifyClick,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading && code.length == 6,
                isLoading = isLoading,
            )

            Spacer(Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }

                if (isResendEnabled) {
                    TextButton(onClick = viewModel::onResendClick) {
                        Text(stringResource(Res.string.otp_resend), fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        text = stringResource(Res.string.otp_resend_in, resendCountdownSec),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
