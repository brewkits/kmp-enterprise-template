package com.kmp.base.feature.authotp.presentation

import com.kmp.base.core.ui.testing.ScreenAccessibilityTest
import com.kmp.base.feature.authotp.api.OtpMethod
import com.kmp.base.feature.authotp.api.OtpSession
import io.mockk.mockk
import org.junit.Test

/** Labels for screen readers and room for large text; see [ScreenAccessibilityTest]. */
class OtpAccessibilityTest(
    fontScale: Float,
) : ScreenAccessibilityTest(fontScale) {
    @Test
    fun theCodeScreenPasses() {
        val session = OtpSession("token", OtpMethod.Sms("+84 *** *** 99"), sentAtMs = 0L, resendCooldownSec = 60)
        val viewModel = OtpViewModel(mockk(relaxed = true), session)
        assertAccessible("+84 *** *** 99") { OtpPage(viewModel, onVerified = {}) }
    }
}
