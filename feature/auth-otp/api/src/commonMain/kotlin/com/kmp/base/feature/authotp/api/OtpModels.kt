package com.kmp.base.feature.authotp.api

import kotlinx.serialization.Serializable

/** Sealed hierarchy for 2FA method selection. */
sealed class OtpMethod {
    /** Time-based one-time password via authenticator app (RFC 6238). */
    data object Totp : OtpMethod()

    /** SMS-based one-time password. */
    data class Sms(
        val maskedPhone: String
    ) : OtpMethod()
}

/** Result of a successful OTP verification. */
@Serializable
data class OtpVerifyResult(
    /** Short-lived token to exchange for full session tokens at the auth endpoint. */
    val upgradeToken: String,
    val userId: String,
)

/** Data needed to display a TOTP enrollment QR code. */
@Serializable
data class TotpEnrollment(
    /** Base-32 encoded secret key (used by authenticator apps). */
    val secret: String,
    /** otpauth:// URI — encode this as a QR code for scanning. */
    val qrUri: String,
    val issuer: String = "KMP Base",
)

/** UI-facing OTP session — passed between screens after initial credential check. */
data class OtpSession(
    val sessionToken: String,
    val method: OtpMethod,
    /** Epoch ms at which the OTP was sent, used for countdown timer. */
    val sentAtMs: Long,
    /** Server-dictated cooldown in seconds before resend is allowed. */
    val resendCooldownSec: Int = 60,
)
