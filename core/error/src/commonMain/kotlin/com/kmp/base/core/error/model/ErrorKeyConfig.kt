package com.kmp.base.core.error.model

import com.kmp.base.core.error.internal.DefaultErrorKeys

/**
 * Type-safe configuration for error message string resource keys.
 *
 * This provides a **compile-time safe** alternative to map-based string key configuration.
 * All keys have sensible defaults that match the built-in strategies.
 *
 * ## Benefits Over Map-Based Configuration
 *
 * - ✅ **Type Safety:** IDE autocomplete, compile-time checking
 * - ✅ **Discoverability:** See all available keys in one place
 * - ✅ **Refactoring Safe:** Rename refactoring works correctly
 * - ✅ **Default Values:** Don't need to specify every key
 *
 * ## Usage
 *
 * ### Example 1: Override Specific Keys (Recommended)
 * ```kotlin
 * val config = ErrorKeyConfig(
 *     sessionExpired = "auth_session_expired",
 *     serverError = "server_error_message",
 *     notFound = "resource_not_found"
 * )
 *
 * val mapper = StringKeyMapper.fromConfig(config)
 * val strategy = BuiltInStrategies.standard(stringKeyMapper = mapper)
 * ```
 *
 * ### Example 2: Use Defaults
 * ```kotlin
 * val config = ErrorKeyConfig()  // All defaults
 * val mapper = StringKeyMapper.fromConfig(config)
 * ```
 *
 * ### Example 3: Prefix All Keys
 * ```kotlin
 * val config = ErrorKeyConfig().withPrefix("msg.errors.")
 * // "error_session_expired" -> "msg.errors.error_session_expired"
 * ```
 *
 * ## Default Key Naming Convention
 *
 * All default keys follow the pattern: `error_<description>`
 * - Example: `error_session_expired`, `error_server`, `error_not_found`
 *
 * ## Required String Resources
 *
 * If using default keys, your `strings.xml` must define:
 * ```xml
 * <!-- Authentication errors -->
 * <string name="error_session_expired">Your session has expired</string>
 * <string name="error_access_denied">Access denied</string>
 *
 * <!-- Server errors -->
 * <string name="error_server">Server error occurred</string>
 * <string name="error_service_unavailable">Service temporarily unavailable</string>
 *
 * <!-- Client errors -->
 * <string name="error_not_found">Resource not found</string>
 * <string name="error_validation">Validation error</string>
 *
 * <!-- Network errors -->
 * <string name="error_network">Network error</string>
 *
 * <!-- Fallback errors -->
 * <string name="error_unknown">Unknown error</string>
 * <string name="error_generic_with_code">Error occurred (code: %d)</string>
 * ```
 */
data class ErrorKeyConfig(
    // ========================================
    // Authentication Errors
    // ========================================
    /**
     * Session expired (401 Unauthorized).
     * User needs to login again.
     *
     * Default: `"error_session_expired"`
     */
    val sessionExpired: String = DefaultErrorKeys.SESSION_EXPIRED,
    /**
     * Access denied (403 Forbidden).
     * User doesn't have permission.
     *
     * Default: `"error_access_denied"`
     */
    val accessDenied: String = DefaultErrorKeys.ACCESS_DENIED,
    /**
     * Generic authentication error.
     * Used in strict strategy for both 401 and 403.
     *
     * Default: `"error_auth"`
     */
    val auth: String = DefaultErrorKeys.AUTH,
    /**
     * Please login (lenient strategy).
     * Softer message for session expiration.
     *
     * Default: `"error_please_login"`
     */
    val pleaseLogin: String = DefaultErrorKeys.PLEASE_LOGIN,
    /**
     * Please sign in (e-commerce strategy).
     * E-commerce specific login prompt.
     *
     * Default: `"error_please_signin"`
     */
    val pleaseSignin: String = DefaultErrorKeys.PLEASE_SIGNIN,
    // ========================================
    // Server Errors (5xx)
    // ========================================
    /**
     * Generic server error (500-599).
     * Something went wrong on the server.
     *
     * Default: `"error_server"`
     */
    val server: String = DefaultErrorKeys.SERVER,
    /**
     * Service unavailable (503).
     * Temporary server issue, can retry.
     *
     * Default: `"error_service_unavailable"`
     */
    val serviceUnavailable: String = DefaultErrorKeys.SERVICE_UNAVAILABLE,
    /**
     * Critical server error (strict strategy).
     * High severity server issue.
     *
     * Default: `"error_server_critical"`
     */
    val serverCritical: String = DefaultErrorKeys.SERVER_CRITICAL,
    /**
     * Server error with retry hint (retry-focused).
     * Suggests user can retry the operation.
     *
     * Default: `"error_server_retry"`
     */
    val serverRetry: String = DefaultErrorKeys.SERVER_RETRY,
    /**
     * Checkout failed, retry (e-commerce).
     * E-commerce specific server error during checkout.
     *
     * Default: `"error_checkout_failed_retry"`
     */
    val checkoutFailedRetry: String = DefaultErrorKeys.CHECKOUT_FAILED_RETRY,
    // ========================================
    // Client Errors (4xx)
    // ========================================
    /**
     * Resource not found (404).
     * The requested resource doesn't exist.
     *
     * Default: `"error_not_found"`
     */
    val notFound: String = DefaultErrorKeys.NOT_FOUND,
    /**
     * Validation error (400, 422).
     * Invalid input or request format.
     *
     * Default: `"error_validation"`
     */
    val validation: String = DefaultErrorKeys.VALIDATION,
    /**
     * Generic client error (strict strategy).
     * Covers all 4xx errors.
     *
     * Default: `"error_client"`
     */
    val client: String = DefaultErrorKeys.CLIENT,
    /**
     * Payment required (402).
     * E-commerce: User needs to complete payment.
     *
     * Default: `"error_payment_required"`
     */
    val paymentRequired: String = DefaultErrorKeys.PAYMENT_REQUIRED,
    /**
     * Item unavailable (409 Conflict).
     * E-commerce: Product out of stock or unavailable.
     *
     * Default: `"error_item_unavailable"`
     */
    val itemUnavailable: String = DefaultErrorKeys.ITEM_UNAVAILABLE,
    /**
     * Product discontinued (410 Gone).
     * E-commerce: Product no longer available.
     *
     * Default: `"error_product_discontinued"`
     */
    val productDiscontinued: String = DefaultErrorKeys.PRODUCT_DISCONTINUED,
    /**
     * Cart invalid (422).
     * E-commerce: Shopping cart has validation errors.
     *
     * Default: `"error_cart_invalid"`
     */
    val cartInvalid: String = DefaultErrorKeys.CART_INVALID,
    /**
     * Retry later (408 Timeout, 429 Rate Limit).
     * Temporary client issue, retry after some time.
     *
     * Default: `"error_retry_later"`
     */
    val retryLater: String = DefaultErrorKeys.RETRY_LATER,
    // ========================================
    // Network Errors
    // ========================================
    /**
     * Generic network error (no HTTP code).
     * Connection failed, timeout, etc.
     *
     * Default: `"error_network"`
     */
    val network: String = DefaultErrorKeys.NETWORK,
    /**
     * Critical network error (strict strategy).
     * High severity network issue.
     *
     * Default: `"error_network_critical"`
     */
    val networkCritical: String = DefaultErrorKeys.NETWORK_CRITICAL,
    /**
     * Network error with retry hint (retry-focused).
     * Suggests user can retry the operation.
     *
     * Default: `"error_network_retry"`
     */
    val networkRetry: String = DefaultErrorKeys.NETWORK_RETRY,
    // ========================================
    // Fallback / Generic Errors
    // ========================================
    /**
     * Unknown error (null code).
     * Unexpected error condition.
     *
     * Default: `"error_unknown"`
     */
    val unknown: String = DefaultErrorKeys.UNKNOWN,
    /**
     * Generic error with code placeholder.
     * Fallback for unhandled status codes.
     * Use `%d` for code interpolation.
     *
     * Default: `"error_generic_with_code"`
     */
    val genericWithCode: String = DefaultErrorKeys.GENERIC_WITH_CODE,
    /**
     * Generic error (no code).
     * Simple fallback message.
     *
     * Default: `"error_generic"`
     */
    val generic: String = DefaultErrorKeys.GENERIC,
    /**
     * Try again (lenient strategy).
     * Simple retry prompt.
     *
     * Default: `"error_try_again"`
     */
    val tryAgain: String = DefaultErrorKeys.TRY_AGAIN,
    /**
     * Something wrong (lenient strategy).
     * Very soft error message.
     *
     * Default: `"error_something_wrong"`
     */
    val somethingWrong: String = DefaultErrorKeys.SOMETHING_WRONG
) {
    /**
     * Creates a new config with a prefix added to all keys.
     *
     * Example:
     * ```kotlin
     * val config = ErrorKeyConfig().withPrefix("msg.errors.")
     * // sessionExpired: "error_session_expired" -> "msg.errors.error_session_expired"
     * ```
     */
    fun withPrefix(prefix: String): ErrorKeyConfig {
        return copy(
            sessionExpired = "$prefix$sessionExpired",
            accessDenied = "$prefix$accessDenied",
            auth = "$prefix$auth",
            pleaseLogin = "$prefix$pleaseLogin",
            pleaseSignin = "$prefix$pleaseSignin",
            server = "$prefix$server",
            serviceUnavailable = "$prefix$serviceUnavailable",
            serverCritical = "$prefix$serverCritical",
            serverRetry = "$prefix$serverRetry",
            checkoutFailedRetry = "$prefix$checkoutFailedRetry",
            notFound = "$prefix$notFound",
            validation = "$prefix$validation",
            client = "$prefix$client",
            paymentRequired = "$prefix$paymentRequired",
            itemUnavailable = "$prefix$itemUnavailable",
            productDiscontinued = "$prefix$productDiscontinued",
            cartInvalid = "$prefix$cartInvalid",
            retryLater = "$prefix$retryLater",
            network = "$prefix$network",
            networkCritical = "$prefix$networkCritical",
            networkRetry = "$prefix$networkRetry",
            unknown = "$prefix$unknown",
            genericWithCode = "$prefix$genericWithCode",
            generic = "$prefix$generic",
            tryAgain = "$prefix$tryAgain",
            somethingWrong = "$prefix$somethingWrong"
        )
    }

    /**
     * Creates a new config with a suffix added to all keys.
     *
     * Example:
     * ```kotlin
     * val config = ErrorKeyConfig().withSuffix("_message")
     * // sessionExpired: "error_session_expired" -> "error_session_expired_message"
     * ```
     */
    fun withSuffix(suffix: String): ErrorKeyConfig {
        return copy(
            sessionExpired = "$sessionExpired$suffix",
            accessDenied = "$accessDenied$suffix",
            auth = "$auth$suffix",
            pleaseLogin = "$pleaseLogin$suffix",
            pleaseSignin = "$pleaseSignin$suffix",
            server = "$server$suffix",
            serviceUnavailable = "$serviceUnavailable$suffix",
            serverCritical = "$serverCritical$suffix",
            serverRetry = "$serverRetry$suffix",
            checkoutFailedRetry = "$checkoutFailedRetry$suffix",
            notFound = "$notFound$suffix",
            validation = "$validation$suffix",
            client = "$client$suffix",
            paymentRequired = "$paymentRequired$suffix",
            itemUnavailable = "$itemUnavailable$suffix",
            productDiscontinued = "$productDiscontinued$suffix",
            cartInvalid = "$cartInvalid$suffix",
            retryLater = "$retryLater$suffix",
            network = "$network$suffix",
            networkCritical = "$networkCritical$suffix",
            networkRetry = "$networkRetry$suffix",
            unknown = "$unknown$suffix",
            genericWithCode = "$genericWithCode$suffix",
            generic = "$generic$suffix",
            tryAgain = "$tryAgain$suffix",
            somethingWrong = "$somethingWrong$suffix"
        )
    }

    companion object {
        /**
         * Default configuration using standard error key naming convention.
         */
        val DEFAULT = ErrorKeyConfig()
    }
}
