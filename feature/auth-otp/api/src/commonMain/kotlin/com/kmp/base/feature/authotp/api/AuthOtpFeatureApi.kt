package com.kmp.base.feature.authotp.api

import androidx.compose.runtime.Composable

public interface AuthOtpFeatureApi {
    @Composable
    public fun OtpScreen(
        session: OtpSession,
        onVerified: () -> Unit
    )
}
