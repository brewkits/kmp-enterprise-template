package com.kmp.base.feature.login.presentation

import kotlin.time.Duration.Companion.milliseconds
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.feature.login.domain.usecase.LoginUseCase
import com.kmp.base.core.common.util.onSuccess
import com.kmp.base.core.common.util.onError
import com.kmp.base.core.common.util.Secret
import com.kmp.base.core.common.util.ValidateUtil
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
    data class ShowError(
        val error: ApiError
    ) : LoginSideEffect()

    /** [messageKey] maps to a string resource resolved in the UI layer. */
    data class ShowMessage(
        val messageKey: String,
        val args: List<String> = emptyList()
    ) : LoginSideEffect()

    data object LoginSuccess : LoginSideEffect()
}

/** Five attempts in five minutes. */
private fun loginRateLimiter() = ClientSideRateLimiter("login", maxAttempts = 5, windowMs = 300_000L)

@Suppress("LongParameterList")
class LoginViewModel(
    private val loginUseCase: LoginUseCase,
    private val biometricAuthManager: BiometricAuthManager,
    private val navigator: Navigator,
    private val sessionManager: SessionManager,
    backgroundDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default,
    private val rateLimiter: ClientSideRateLimiter = loginRateLimiter(),
    prefillDemoCredentials: Boolean = false,
) : BaseMviViewModel<LoginState, LoginSideEffect>(
        initialState =
            if (prefillDemoCredentials) LoginState(email = DEMO_EMAIL, password = DEMO_PASSWORD) else LoginState(),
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

    /** [title] and [subtitle] come from the screen, already localised (login_biometric_*). */
    fun authenticateWithBiometrics(
        title: String,
        subtitle: String
    ) {
        execute {
            val result = biometricAuthManager.authenticate(title = title, subtitle = subtitle)

            when (result) {
                is BiometricResult.Success -> {
                    postSideEffect(LoginSideEffect.ShowMessage(MSG_BIOMETRIC_SUCCESS))
                }

                is BiometricResult.Error -> {
                    // result.message is platform text (often English, sometimes empty), not a
                    // message key: show the app's own localised message instead.
                    com.kmp.base.core.logger.AppLogger
                        .w("LoginViewModel", "Biometric authentication failed: ${result.message}")
                    postSideEffect(LoginSideEffect.ShowMessage(MSG_BIOMETRIC_FAILED))
                }

                else -> {}
            }
        }
    }

    fun login() {
        execute {
            // Client-side brute force protection: max 5 attempts per 5-minute window
            // A second tap while a request is in flight would read the already cleared password.
            if (state.isLoading) return@execute

            val currentEmail = state.email.trim()
            // Not trimmed: leading and trailing spaces are legal password characters.
            val currentPassword = state.password

            // SECURITY HARDENING: Wipe raw password from state IMMEDIATELY
            if (currentPassword.isBlank()) {
                reduce { copy(passwordError = ApiError(messageKey = ERROR_REQUIRED_PASSWORD)) }
                return@execute
            }

            // A typo never reaches the server, so it must not use up an attempt.
            if (!ValidateUtil.isValidEmail(currentEmail)) {
                reduce { copy(emailError = ApiError(messageKey = ERROR_INVALID_EMAIL)) }
                return@execute
            }

            if (!rateLimiter.checkAndRecord()) {
                val cooldownSec = rateLimiter.remainingCooldownMs().milliseconds.inWholeSeconds
                postSideEffect(LoginSideEffect.ShowMessage(MSG_RATE_LIMIT, listOf(cooldownSec.toString())))
                return@execute
            }

            reduce { copy(email = currentEmail, password = "", isLoading = true) }

            val secretPassword = Secret.fromString(currentPassword)

            launchEffect(
                // A failure outside the DataResult contract (secure storage refusing the token,
                // a parse error) used to escape to the global handler and leave the button
                // spinning forever.
                onFailure = {
                    secretPassword.wipe()
                    dispatch(UiAction.ShowError(ApiError(messageKey = ERROR_GENERIC)))
                    reduce { copy(isLoading = false) }
                }
            ) {
                collectLogin(currentEmail, secretPassword)
            }
        }
    }

    private suspend fun collectLogin(
        currentEmail: String,
        secretPassword: Secret
    ) {
        sessionManager.awaitLogout()
        loginUseCase(currentEmail, secretPassword).collect { result ->
            secretPassword.wipe()

            execute {
                result
                    .onSuccess {
                        // Mark session active BEFORE navigating (GuardedNavigator checks this)
                        sessionManager.onLoginSuccess(it.id)
                        // Navigate directly via Bus — no SideEffect, no callback needed
                        // Clear Login from the back stack so Back does not return to it.
                        navigator.navigateAndClear(NavRoute.Home())
                        postSideEffect(LoginSideEffect.LoginSuccess)
                        reduce { copy(isLoading = false) }
                    }.onError {
                        if (it.messageKey == ERROR_INVALID_EMAIL) {
                            reduce { copy(emailError = it, isLoading = false) }
                        } else {
                            dispatch(UiAction.ShowError(it))
                            reduce { copy(isLoading = false) }
                        }
                    }
            }
        }
    }

    companion object {
        const val DEMO_EMAIL = "demo@brewkits.dev"
        const val DEMO_PASSWORD = "demo123"
        const val ERROR_INVALID_EMAIL = "validation.email.invalid"
        const val ERROR_REQUIRED_PASSWORD = "validation.password.required"
        const val MSG_RATE_LIMIT = "login.rate_limit"
        const val MSG_BIOMETRIC_SUCCESS = "login.biometric_success"
        const val ERROR_GENERIC = "error_generic"
        const val MSG_BIOMETRIC_FAILED = "login.biometric_failed"
    }
}
