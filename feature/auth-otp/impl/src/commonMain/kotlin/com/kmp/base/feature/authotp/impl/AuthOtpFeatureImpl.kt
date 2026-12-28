package com.kmp.base.feature.authotp.impl

import com.kmp.base.feature.authotp.api.OtpSession
import org.koin.core.parameter.parametersOf
import androidx.compose.runtime.Composable
import com.kmp.base.feature.authotp.api.AuthOtpFeatureApi
import com.kmp.base.feature.authotp.presentation.OtpPage
import com.kmp.base.feature.authotp.presentation.OtpViewModel
import org.koin.compose.viewmodel.koinViewModel

internal class AuthOtpFeatureImpl : AuthOtpFeatureApi {
    @Composable
    override fun OtpScreen(
        session: OtpSession,
        onVerified: () -> Unit
    ) {
        val viewModel = koinViewModel<OtpViewModel>(key = session.sessionToken) { parametersOf(session) }
        OtpPage(
            viewModel = viewModel,
            onVerified = onVerified
        )
    }
}
