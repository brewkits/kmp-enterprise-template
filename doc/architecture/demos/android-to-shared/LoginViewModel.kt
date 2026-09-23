package com.kmp.base.demos.android_to_shared

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/*
 * Purpose: Illustrates Shared ViewModel being called from Android
 * with detailed logging to understand the flow.
 */

/**
 * 🎯 PROBLEM: Need to share business logic between iOS and Android.
 * - Same logic but written twice.
 * - Bug must be fixed twice.
 * - Tests must be written twice.
 *
 * SOLUTION: Common ViewModel in commonMain.
 * - iOS and Android use the same instance.
 * - Use StateFlow for reactive UI.
 */

sealed class LoginState {
    object Idle : LoginState()

    object Loading : LoginState()

    data class Success(
        val token: String
    ) : LoginState()

    data class Error(
        val message: String
    ) : LoginState()
}

class SharedLoginViewModel(
    private val authRepository: IAuthRepository
) {
    private val _uiState = MutableStateFlow<LoginState>(LoginState.Idle)
    val uiState: StateFlow<LoginState> = _uiState

    private val scope = CoroutineScope(Dispatchers.Main)

    fun login(
        user: String,
        pass: String
    ) {
        scope.launch {
            println("Shared: Starting login flow for $user")
            _uiState.value = LoginState.Loading

            val success = authRepository.login(user, pass)

            if (success) {
                println("Shared: Login success")
                _uiState.value = LoginState.Success("TOKEN_123")
            } else {
                println("Shared: Login failed")
                _uiState.value = LoginState.Error("Invalid credentials")
            }
        }
    }
}
