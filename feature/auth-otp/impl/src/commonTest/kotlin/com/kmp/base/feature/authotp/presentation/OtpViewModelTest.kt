package com.kmp.base.feature.authotp.presentation

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.feature.authotp.api.OtpMethod
import com.kmp.base.feature.authotp.api.OtpRepository
import com.kmp.base.feature.authotp.api.OtpSession
import com.kmp.base.feature.authotp.api.OtpVerifyResult
import com.kmp.base.feature.authotp.api.TotpEnrollment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OtpViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private val validSession = OtpSession(
        sessionToken = "sess_token_123",
        method = OtpMethod.Sms("+84 *** *** 99"),
        sentAtMs = 0L,
        resendCooldownSec = 60,
    )

    private class FakeOtpRepository(
        private val verifySuccess: Boolean = true,
        private val resend: () -> Flow<DataResult<Unit>> = { flowOf(DataResult.Success(Unit)) },
    ) : OtpRepository {
        override fun sendSmsOtp(phoneNumber: String) = flowOf(DataResult.Success(Unit))

        override fun verifyOtp(
            code: String,
            sessionToken: String
        ) = if (verifySuccess) {
            flowOf(DataResult.Success(OtpVerifyResult(upgradeToken = "upg_tok", userId = "u1")))
        } else {
            flowOf(
                DataResult.Error(
                    com.kmp.base.core.error.model
                        .ApiError(messageKey = "otp.code.invalid")
                )
            )
        }

        override fun resendOtp(sessionToken: String) = resend()

        override fun generateTotpSecret(userId: String) =
            flowOf(
                DataResult.Success(TotpEnrollment("secret", "otpauth://totp/KMP?secret=secret"))
            )

        override fun confirmTotpEnrollment(
            userId: String,
            secret: String,
            code: String
        ) = flowOf(DataResult.Success(Unit))
    }

    private lateinit var viewModel: OtpViewModel

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        viewModel = OtpViewModel(
            otpRepository = FakeOtpRepository(),
            session = validSession,
            backgroundDispatcher = testDispatcher,
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state has empty code and session`() =
        runTest(testDispatcher) {
            assertEquals("", viewModel.state.value.code)
            assertFalse(viewModel.state.value.isLoading)
            assertNotNull(viewModel.state.value.otpSession)
            assertEquals(60, viewModel.state.value.resendCountdownSec)
            assertFalse(viewModel.state.value.isResendEnabled)
        }

    @Test
    fun `onCodeChanged filters non-digits and caps at 6 chars`() =
        runTest(testDispatcher) {
            viewModel.onCodeChanged("12a3b4c5d6e7")
            advanceUntilIdle()
            assertEquals("123456", viewModel.state.value.code)
        }

    @Test
    fun `verify with short code shows error`() =
        runTest(testDispatcher) {
            viewModel.onCodeChanged("123")
            advanceUntilIdle()

            viewModel.onVerifyClick()
            advanceUntilIdle()

            assertNotNull(viewModel.state.value.codeError)
            assertEquals(
                OtpViewModel.ERROR_INVALID_CODE,
                viewModel.state.value.codeError
                    ?.messageKey
            )
        }

    @Test
    fun `verify success clears loading`() =
        runTest(testDispatcher) {
            viewModel.onCodeChanged("654321")
            advanceUntilIdle()

            viewModel.onVerifyClick()
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isLoading)
        }

    @Test
    fun `verify failure sets codeError`() =
        runTest(testDispatcher) {
            Dispatchers.resetMain()
            Dispatchers.setMain(testDispatcher)
            val vm = OtpViewModel(
                otpRepository = FakeOtpRepository(verifySuccess = false),
                session = validSession,
                backgroundDispatcher = testDispatcher,
            )
            vm.onCodeChanged("999999")
            advanceUntilIdle()

            vm.onVerifyClick()
            advanceUntilIdle()

            assertNotNull(vm.state.value.codeError)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `resend click when not enabled does nothing`() =
        runTest(testDispatcher) {
            // resendEnabled is false initially
            assertFalse(viewModel.state.value.isResendEnabled)
            viewModel.onResendClick()
            advanceUntilIdle()
            // loading should not have been triggered
            assertFalse(viewModel.state.value.isLoading)
        }

    private fun afterCooldown(resend: () -> Flow<DataResult<Unit>>) =
        OtpViewModel(
            otpRepository = FakeOtpRepository(resend = resend),
            session = validSession,
            backgroundDispatcher = testDispatcher,
        )

    @Test
    fun `a new code can be asked for once the wait is over and starts a new wait`() =
        runTest(testDispatcher) {
            var sent = 0
            val vm = afterCooldown {
                sent++
                flowOf(DataResult.Success(Unit))
            }
            advanceTimeBy(61_000)
            assertTrue(vm.state.value.isResendEnabled)

            vm.onResendClick()
            vm.onResendClick()
            advanceTimeBy(1)

            assertEquals(1, sent)
            assertFalse(vm.state.value.isResendEnabled)
            assertTrue(vm.state.value.resendCountdownSec > 0)
            advanceUntilIdle()
            assertTrue(vm.state.value.isResendEnabled)
        }

    @Test
    fun `a refused resend says so and can be tried again`() =
        runTest(testDispatcher) {
            val vm = afterCooldown { flowOf(DataResult.Error(ApiError(messageKey = "error_network"))) }
            advanceUntilIdle()
            vm.onResendClick()
            advanceUntilIdle()

            assertEquals(
                "error_network",
                vm.state.value.codeError
                    ?.messageKey
            )
            assertTrue(vm.state.value.isResendEnabled)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `a crash while resending does not leave the screen loading`() =
        runTest(testDispatcher) {
            val vm = afterCooldown { error("boom") }
            advanceUntilIdle()
            vm.onResendClick()
            advanceUntilIdle()

            assertTrue(vm.state.value.isResendEnabled)
            assertFalse(vm.state.value.isLoading)
        }
}
