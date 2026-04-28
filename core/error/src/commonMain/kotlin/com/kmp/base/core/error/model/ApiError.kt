package com.kmp.base.core.error.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Standard API error model with adaptive backend support.
 *
 * Supports 3 levels of backend maturity:
 * - **Level 1**: HTTP code only (client infers severity/action from HTTP status)
 * - **Level 2**: Code + messageKey (client infers severity from HTTP status)
 * - **Level 3**: Full control (backend specifies severity, action, and actionData)
 *
 * The error normalizer automatically detects the backend level and fills missing fields.
 *
 * @property code Error code (can be HTTP status code or business error code)
 * @property messageKey i18n message key for localization
 * @property messageArgs Arguments to format into the message (e.g., ["John", "5"])
 * @property severity UI presentation level (LOW, MEDIUM, HIGH, CRITICAL)
 * @property action Action to trigger (NONE, LOGOUT, RETRY, DEEP_LINK, OPEN_WEB)
 * @property actionData Additional data for action (URL for OPEN_WEB, deep link for DEEP_LINK)
 */
@Serializable
data class ApiError(
    val code: String? = null,
    val messageKey: String? = null,
    val messageArgs: List<String>? = null,
    // Level 3 backend fields
    // FIX: was `ErrorSeverity.LOW` as default, which the normalizer used as a sentinel
    // meaning "not provided by backend". This caused intentional LOW-severity errors
    // from the backend to be overridden by the strategy. Null unambiguously means
    // "backend did not specify" — non-null means "backend explicitly set this value".
    val severity: ErrorSeverity? = null,
    val action: ErrorAction = ErrorAction.NONE,
    @SerialName("action_data")
    val actionData: String? = null // URL for OPEN_WEB, deeplink for DEEP_LINK
)
