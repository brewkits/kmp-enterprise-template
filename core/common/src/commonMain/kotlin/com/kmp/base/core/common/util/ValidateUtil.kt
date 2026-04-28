package com.kmp.base.core.common.util

object ValidateUtil {
    // More inclusive regex for general email validation
    private val EMAIL_REGEX = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$".toRegex()

    fun isValidEmail(email: String): Boolean {
        return email.isNotBlank() && email.matches(EMAIL_REGEX)
    }
}
