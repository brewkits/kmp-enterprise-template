package com.kmp.base.demos.android_to_shared

/**
 * Purpose: Android Composable calling Shared ViewModel.
 */

/*
@Composable
fun LoginScreen(viewModel: SharedLoginViewModel) {
    val state by viewModel.uiState.collectAsState()

    Column {
        when (state) {
            is LoginState.Idle -> {
                Button(onClick = { viewModel.login("admin", "123") }) {
                    Text("Login")
                }
            }
            is LoginState.Loading -> CircularProgressIndicator()
            is LoginState.Success -> Text("Welcome! Token: ${(state as LoginState.Success).token}")
            is LoginState.Error -> Text("Error: ${(state as LoginState.Error).message}")
        }
    }
}
*/
