package com.kmp.base.feature.login.impl

import androidx.compose.runtime.Composable
import com.kmp.base.feature.login.api.LoginFeatureApi
import com.kmp.base.feature.login.presentation.LoginPage

class LoginFeatureImpl : LoginFeatureApi {
    @Composable
    override fun LoginScreen() {
        LoginPage()
    }
}
