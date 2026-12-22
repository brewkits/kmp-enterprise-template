package com.kmp.base.feature.authotp.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.feature.authotp.api.OtpRepository
import com.kmp.base.feature.authotp.api.OtpSession
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay

@Immutable
data class OtpState(
    val code: String = "",
    val codeError: ApiError? = null,
    val isLoading: Boolean = false,
    val isResendEnabled: Boolean = false,
    val resendCountdownSec: Int = 60,
    val otpSession: OtpSession? = null,
)

sealed class OtpSideEffect {
    data class ShowError(
        val error: ApiError
    ) : OtpSideEffect()

    data object VerifySuccess : OtpSideEffect()

    data object ResendSuccess : OtpSideEffect()
}

class OtpViewModel(
    private val otpRepository: OtpRepository,
    private val session: OtpSession,
    backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : BaseMviViewModel<OtpState, OtpSideEffect>(
        initialState = OtpState(
            otpSession = session,
            resendCountdownSec = session.resendCooldownSec,
            isResendEnabled = false,
        ),
        backgroundDispatcher = backgroundDispatcher,
    ) {
    init {
        startCountdown()
    }

    private fun startCountdown() {
        launchEffect {
            var remaining = session.resendCooldownSec
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                val r = remaining
                execute {
                    reduce { copy(resendCountdownSec = r, isResendEnabled = r == 0) }
                }
            }
        }
    }

    fun onCodeChanged(value: String) {
        execute {
            // Ignored while verifying, so one code is never submitted twice.
            if (state.isLoading) return@execute
            val clean = value.filter { it.isDigit() }.take(6)
            reduce { copy(code = clean, codeError = null) }
            if (clean.length == 6) {
                reduce { copy(isLoading = true) }
                launchEffect(onFailure = { onEffectFailed() }) { verifyInternal(clean) }
            }
        }
    }

    fun onVerifyClick() {
        execute {
            if (state.isLoading) return@execute
            val currentCode = state.code
            if (currentCode.length < 6) {
                reduce { copy(codeError = ApiError(messageKey = ERROR_INVALID_CODE)) }
                return@execute
            }
            reduce { copy(isLoading = true, codeError = null) }
            launchEffect(onFailure = { onEffectFailed() }) { verifyInternal(currentCode) }
        }
    }

    private suspend fun verifyInternal(code: String) {
        otpRepository.verifyOtp(code, session.sessionToken).collect { result ->
            when (result) {
                is DataResult.Success -> {
                    execute {
                        postSideEffect(OtpSideEffect.VerifySuccess)
                        reduce { copy(isLoading = false) }
                    }
                }

                is DataResult.Error -> {
                    execute {
                        val err = result.apiError
                        reduce { copy(isLoading = false, codeError = err) }
                    }
                }

                is DataResult.Loading -> { /* no-op */ }
            }
        }
    }

    fun onResendClick() {
        execute {
            if (!state.isResendEnabled) return@execute
            reduce { copy(isLoading = true, isResendEnabled = false) }
            launchEffect(onFailure = { onEffectFailed(resendEnabled = true) }) {
                otpRepository.resendOtp(session.sessionToken).collect { result ->
                    when (result) {
                        is DataResult.Success -> {
                            val cooldown = session.resendCooldownSec
                            execute {
                                postSideEffect(OtpSideEffect.ResendSuccess)
                                reduce { copy(isLoading = false, resendCountdownSec = cooldown) }
                            }
                            startCountdown()
                        }

                        is DataResult.Error -> {
                            execute {
                                reduce { copy(isLoading = false, isResendEnabled = true) }
                            }
                        }

                        is DataResult.Loading -> { /* no-op */ }
                    }
                }
            }
        }
    }

    /** An unexpected exception in verify/resend: stop the spinner and show a generic error. */
    private suspend fun com.kmp.base.core.common.mvi.ExtendedMviScope<OtpState, OtpSideEffect>.onEffectFailed(
        resendEnabled: Boolean = state.isResendEnabled
    ) {
        postSideEffect(OtpSideEffect.ShowError(ApiError(messageKey = ERROR_GENERIC)))
        reduce { copy(isLoading = false, isResendEnabled = resendEnabled) }
    }

    companion object {
        const val ERROR_GENERIC = "error_generic"
        const val ERROR_INVALID_CODE = "otp.code.invalid"
    }
}
