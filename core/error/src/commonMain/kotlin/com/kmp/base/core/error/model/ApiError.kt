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
    // Null means "the backend did not specify", non-null means "the backend set this value". A
    // default such as LOW could not be told apart from a severity the backend chose, and the
    // strategy would override it.
    val severity: ErrorSeverity? = null,
    val action: ErrorAction = ErrorAction.NONE,
    @SerialName("action_data")
    val actionData: String? = null // URL for OPEN_WEB, deeplink for DEEP_LINK
)
