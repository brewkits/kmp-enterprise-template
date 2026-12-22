package com.kmp.base.feature.login.presentation

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.kmp.base.core.ui.mvi.collectAsEffect
import com.kmp.base.core.ui.mvi.CollectUiActions
import com.kmp.base.core.ui.mvi.LocalUiActionHandler
import com.kmp.base.core.common.mvi.UiAction
import com.kmp.base.core.ui.i18n.resolveMessage
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.component.TextFormField
import com.kmp.base.core.ui.theme.*
import com.kmp.base.core.ui.components.BrewKitsLogo
import com.kmp.base.core.ui.util.subtleNoise
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.login_app_name
import com.kmp.base.core.ui.login_app_tagline
import com.kmp.base.core.ui.login_biometric_success
import com.kmp.base.core.ui.msg_generic_error
import com.kmp.base.core.ui.login_button_submit
import com.kmp.base.core.ui.login_field_email
import com.kmp.base.core.ui.login_field_password
import com.kmp.base.core.ui.login_rate_limit
import com.kmp.base.core.ui.please_input_valid_email
import com.kmp.base.core.ui.required_password
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
private fun ApiError.toDisplayMessage(): String =
    when (messageKey) {
        LoginViewModel.ERROR_INVALID_EMAIL -> stringResource(Res.string.please_input_valid_email)
        LoginViewModel.ERROR_REQUIRED_PASSWORD -> stringResource(Res.string.required_password)
        else -> messageKey.orEmpty()
    }

@Composable
private fun LoginSideEffect.ShowMessage.toDisplayText(): String =
    when (messageKey) {
        LoginViewModel.MSG_RATE_LIMIT -> stringResource(Res.string.login_rate_limit, args.firstOrNull() ?: "0")
        LoginViewModel.MSG_BIOMETRIC_SUCCESS -> stringResource(Res.string.login_biometric_success)
        LoginViewModel.MSG_BIOMETRIC_FAILED -> stringResource(Res.string.msg_generic_error)
        else -> messageKey
    }

@Composable
fun LoginPage(viewModel: LoginViewModel = koinViewModel()) {
    val handleUiAction = LocalUiActionHandler.current
    CollectUiActions(viewModel)
    viewModel.sideEffect.collectAsEffect { effect ->
        when (effect) {
            is LoginSideEffect.ShowError -> {
                handleUiAction(UiAction.ShowError(effect.error))
            }

            is LoginSideEffect.ShowMessage -> {
                handleUiAction(UiAction.ShowToast(resolveMessage(effect.messageKey, effect.args)))
            }

            // Navigation is already done by the ViewModel.
            LoginSideEffect.LoginSuccess -> {
                Unit
            }
        }
    }
    val state by viewModel.state.collectAsState()
    val colors = AppTheme.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
            .subtleNoise()
    ) {
        // Decorative background element
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.4f)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(BrewKitsPrimary.copy(alpha = 0.1f), Color.Transparent)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            BrewKitsLogo(size = 80.dp)

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(Res.string.login_app_name),
                style = AppTheme.typography.h1,
                color = colors.textPrimary
            )
            Text(
                text = stringResource(Res.string.login_app_tagline),
                style = AppTheme.typography.subheadline,
                color = colors.textSecondary
            )

            Spacer(modifier = Modifier.height(48.dp))

            TextFormField(
                modifier = Modifier.testTag("email_field"),
                value = state.email,
                onValueChange = { viewModel.onEmailChanged(it) },
                placeholder = stringResource(Res.string.login_field_email),
                errorText = state.emailError?.toDisplayMessage(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
            )

            Spacer(modifier = Modifier.height(16.dp))

            TextFormField(
                modifier = Modifier.testTag("password_field"),
                value = state.password,
                onValueChange = { viewModel.onPasswordChanged(it) },
                placeholder = stringResource(Res.string.login_field_password),
                errorText = state.passwordError?.toDisplayMessage(),
                isPassword = true
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = { viewModel.login() },
                modifier = Modifier
                    // Stable handle for UI automation (:benchmark macrobenchmarks).
                    .testTag("login_button")
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                enabled = !state.isLoading
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Text(stringResource(Res.string.login_button_submit), style = AppTheme.typography.button)
                }
            }
        }
    }
}
