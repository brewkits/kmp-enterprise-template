package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.auth.BiometricResult
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.send_auth_subtitle
import com.kmp.base.core.ui.send_auth_title
import org.jetbrains.compose.resources.getString

enum class Authorization {
    APPROVED,

    /** The user cancelled or failed the check: nothing is sent. */
    DECLINED,

    /** This device cannot check (no biometrics, PIN or pattern): the review step stands alone. */
    UNAVAILABLE,
}

/** Step-up check before money leaves the account: the user proves, again, that it is them. */
fun interface TransferAuthorizer {
    suspend fun authorize(
        payeeName: String,
        amount: Money,
        currency: String,
    ): Authorization

    companion object {
        /** No check: the review step alone (tests, and builds that opt out). */
        val None = TransferAuthorizer { _, _, _ -> Authorization.UNAVAILABLE }
    }
}

/**
 * The platform's own prompt (BiometricPrompt with device-credential fallback / LocalAuthentication),
 * worded with what is about to be sent so the user approves this transfer, not "the app".
 */
class BiometricTransferAuthorizer(
    private val biometrics: BiometricAuthManager,
) : TransferAuthorizer {
    override suspend fun authorize(
        payeeName: String,
        amount: Money,
        currency: String,
    ): Authorization {
        if (!biometrics.isAvailable()) return Authorization.UNAVAILABLE
        val result = biometrics.authenticate(
            title = getString(Res.string.send_auth_title),
            subtitle = getString(Res.string.send_auth_subtitle, amount.format(currency), payeeName),
        )
        return if (result == BiometricResult.Success) Authorization.APPROVED else Authorization.DECLINED
    }
}
