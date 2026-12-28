package com.kmp.base.feature.login.api

import androidx.compose.runtime.Composable

/**
 * Public API for the Login feature.
 * Navigation after login is handled internally via [Navigator] — no callback needed.
 */
interface LoginFeatureApi {
    @Composable
    fun LoginScreen()
}
