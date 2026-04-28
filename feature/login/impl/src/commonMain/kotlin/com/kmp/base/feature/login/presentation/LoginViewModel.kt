package com.kmp.base.feature.login.presentation

import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.repository.LoginRepository
import com.kmp.base.core.common.util.ValidateUtil
import com.kmp.base.core.common.util.onSuccess
import com.kmp.base.core.common.util.onError
import com.kmp.base.core.common.util.Secret
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.common.mvi.UiAction
import com.kmp.base.core.navigation.NavRoute
import com.kmp.base.core.navigation.Navigator
import com.kmp.base.core.common.util.SessionManager

import androidx.compose.runtime.Immutable

import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.auth.BiometricResult
import com.kmp.base.core.network.resilience.ClientSideRateLimiter

@Immutable
data class LoginState(
    val email: String = "",
    val emailError: ApiError? = null,
    val password: String = "", // Used for UI binding only
    val passwordError: ApiError? = null,
    val isLoading: Boolean = false,
    val isBiometricAvailable: Boolean = false
)

sealed class LoginSideEffect {
    data class ShowError(val error: ApiError) : LoginSideEffect()

    /** [messageKey] maps to a string resource resolved in the UI layer. */
    data class ShowMessage(val messageKey: String, val args: List<String> = emptyList()) : LoginSideEffect()

    data object LoginSuccess : LoginSideEffect()
}

class LoginViewModel(
    private val loginRepository: LoginRepository,
    private val biometricAuthManager: BiometricAuthManager,
    private val navigator: Navigator,
    private val sessionManager: SessionManager,
    backgroundDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default,
    private val rateLimiter: ClientSideRateLimiter = ClientSideRateLimiter("login", maxAttempts = 5, windowMs = 300_000L),
) : BaseMviViewModel<LoginState, LoginSideEffect>(
        initialState = LoginState(),
        backgroundDispatcher = backgroundDispatcher
    ) {
    init {
        checkBiometricAvailability()
    }

    private fun checkBiometricAvailability() {
        execute {
            val isAvailable = biometricAuthManager.isAvailable()
            reduce { copy(isBiometricAvailable = isAvailable) }
        }
    }

    fun onEmailChanged(email: String) {
        execute {
            reduce { copy(email = email, emailError = null) }
        }
    }

    fun onPasswordChanged(password: String) {
        execute {
            reduce { copy(password = password, passwordError = null) }
        }
    }

    fun authenticateWithBiometrics() {
        execute {
            val result = biometricAuthManager.authenticate(
                title = "Biometric Login",
                subtitle = "Log in using your biometric credential"
            )

            when (result) {
                is BiometricResult.Success -> {
                    postSideEffect(LoginSideEffect.ShowMessage(MSG_BIOMETRIC_SUCCESS))
                }
                is BiometricResult.Error -> postSideEffect(LoginSideEffect.ShowMessage(result.message))
                else -> {}
            }
        }
    }

    fun login() {
        execute {
            // Client-side brute force protection: max 5 attempts per 5-minute window
            if (!rateLimiter.checkAndRecord()) {
                val cooldownSec = rateLimiter.remainingCooldownMs() / 1000
                postSideEffect(LoginSideEffect.ShowMessage(MSG_RATE_LIMIT, listOf(cooldownSec.toString())))
                return@execute
            }

            val currentEmail = state.email.trim()
            val currentPassword = state.password.trim()

            // 🛡️ SECURITY HARDENING: Wipe raw password from state IMMEDIATELY
            // and normalize email before any validation or early returns.
            reduce { copy(email = currentEmail, password = "", isLoading = true) }

            val secretPassword = Secret.fromString(currentPassword)

            var emailErr: ApiError? = null
            var passwordErr: ApiError? = null

            if (currentEmail.isBlank() || !ValidateUtil.isValidEmail(currentEmail)) {
                emailErr = ApiError(messageKey = ERROR_INVALID_EMAIL)
            }
            if (currentPassword.isBlank()) {
                passwordErr = ApiError(messageKey = ERROR_REQUIRED_PASSWORD)
            }

            if (emailErr != null || passwordErr != null) {
                secretPassword.wipe()
                reduce { copy(emailError = emailErr, passwordError = passwordErr, isLoading = false) }
                return@execute
            }

            launchEffect {
                loginRepository.login(LoginRequest(currentEmail, secretPassword)).collect { result ->
                    secretPassword.wipe()

                    execute {
                        result.onSuccess {
                            // Mark session active BEFORE navigating (GuardedNavigator checks this)
                            sessionManager.onLoginSuccess(it.id)
                            // Navigate directly via Bus — no SideEffect, no callback needed
                            navigator.navigateTo(NavRoute.Home)
                            postSideEffect(LoginSideEffect.LoginSuccess)
                            reduce { copy(isLoading = false) }
                        }.onError {
                            dispatch(UiAction.ShowError(it))
                            reduce { copy(isLoading = false) }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val ERROR_INVALID_EMAIL = "validation.email.invalid"
        const val ERROR_REQUIRED_PASSWORD = "validation.password.required"
        const val MSG_RATE_LIMIT = "login.rate_limit"
        const val MSG_BIOMETRIC_SUCCESS = "login.biometric_success"
    }
}
