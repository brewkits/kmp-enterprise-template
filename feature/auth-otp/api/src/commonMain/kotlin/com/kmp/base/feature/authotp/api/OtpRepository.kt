package com.kmp.base.feature.authotp.api

import com.kmp.base.core.common.model.DataResult
import kotlinx.coroutines.flow.Flow

/**
 * Contract for the 2FA/OTP authentication repository.
 * Supports both SMS OTP and TOTP (RFC 6238) flows.
 */
interface OtpRepository {
    /** Send an SMS OTP to the given phone number. */
    fun sendSmsOtp(phoneNumber: String): Flow<DataResult<Unit>>

    /** Verify a 6-digit OTP code (SMS or TOTP). */
    fun verifyOtp(
        code: String,
        sessionToken: String
    ): Flow<DataResult<OtpVerifyResult>>

    /** Resend OTP — respects server-side cooldown. */
    fun resendOtp(sessionToken: String): Flow<DataResult<Unit>>

    /** Generate a TOTP secret for enrollment (QR code display). */
    fun generateTotpSecret(userId: String): Flow<DataResult<TotpEnrollment>>

    /** Confirm TOTP enrollment by verifying a code from the authenticator app. */
    fun confirmTotpEnrollment(
        userId: String,
        secret: String,
        code: String,
    ): Flow<DataResult<Unit>>
}
