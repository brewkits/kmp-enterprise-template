package com.kmp.base.feature.authotp.impl

import androidx.compose.runtime.Composable
import com.kmp.base.feature.authotp.api.AuthOtpFeatureApi
import com.kmp.base.feature.authotp.presentation.OtpPage
import com.kmp.base.feature.authotp.presentation.OtpViewModel
import org.koin.compose.viewmodel.koinViewModel

internal class AuthOtpFeatureImpl : AuthOtpFeatureApi {
    @Composable
    override fun OtpScreen(onVerified: () -> Unit) {
        val viewModel = koinViewModel<OtpViewModel>()
        OtpPage(
            viewModel = viewModel,
            onVerified = onVerified
        )
    }
}
