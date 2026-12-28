package com.kmp.base.core.error.internal

/**
 * Internal constants for default error message string resource keys.
 *
 * **Purpose:**
 * - Single Source of Truth for all default error key strings
 * - Prevents typos across ErrorKeyConfig, StringKeyMapper, and BuiltInStrategies
 * - Internal visibility - not exposed to external users
 *
 * **Usage:**
 * - ErrorKeyConfig uses these as default values
 * - StringKeyMapper.fromConfig uses these as map keys
 * - BuiltInStrategies uses these when calling mapper.map()
 *
 * This ensures consistency across all three components.
 */
internal object DefaultErrorKeys {
    // ========================================
    // Authentication Errors
    // ========================================

    const val SESSION_EXPIRED = "error_session_expired"
    const val ACCESS_DENIED = "error_access_denied"
    const val AUTH = "error_auth"
    const val PLEASE_LOGIN = "error_please_login"
    const val PLEASE_SIGNIN = "error_please_signin"

    // ========================================
    // Server Errors (5xx)
    // ========================================

    const val SERVER = "error_server"
    const val SERVICE_UNAVAILABLE = "error_service_unavailable"
    const val SERVER_CRITICAL = "error_server_critical"
    const val SERVER_RETRY = "error_server_retry"
    const val CHECKOUT_FAILED_RETRY = "error_checkout_failed_retry"

    // ========================================
    // Client Errors (4xx)
    // ========================================

    const val NOT_FOUND = "error_not_found"
    const val VALIDATION = "error_validation"
    const val CLIENT = "error_client"
    const val PAYMENT_REQUIRED = "error_payment_required"
    const val ITEM_UNAVAILABLE = "error_item_unavailable"
    const val PRODUCT_DISCONTINUED = "error_product_discontinued"
    const val CART_INVALID = "error_cart_invalid"
    const val RETRY_LATER = "error_retry_later"

    // ========================================
    // Network Errors
    // ========================================

    const val NETWORK = "error_network"
    const val NETWORK_CRITICAL = "error_network_critical"
    const val NETWORK_RETRY = "error_network_retry"
    const val TIMEOUT = "error_timeout"
    const val NETWORK_OFFLINE = "error_network_offline"

    // ========================================
    // Fallback / Generic Errors
    // ========================================

    const val UNKNOWN = "error_unknown"
    const val GENERIC_WITH_CODE = "error_generic_with_code"
    const val GENERIC = "error_generic"
    const val TRY_AGAIN = "error_try_again"
    const val SOMETHING_WRONG = "error_something_wrong"
    const val PARSING = "error_parsing"
}
