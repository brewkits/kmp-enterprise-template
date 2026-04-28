package com.kmp.base.core.error.model

import kotlinx.serialization.Serializable

@Serializable
enum class ErrorAction {
    NONE, // Just show the error
    DISMISS, // User dismisses the error
    RETRY, // Trigger a retry of the last request
    LOGOUT, // Force logout the user
    UPDATE, // Force app update
    DEEP_LINK, // Navigate to a specific screen
    OPEN_WEB // Open a website
}
