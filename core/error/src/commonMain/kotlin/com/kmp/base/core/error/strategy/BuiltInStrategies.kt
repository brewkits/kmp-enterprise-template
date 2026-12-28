package com.kmp.base.core.error.strategy

import com.kmp.base.core.error.internal.DefaultErrorKeys
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity

/**
 * Collection of built-in error mapping strategies.
 *
 * ## String Key Customization
 *
 * All strategies use default string resource keys like:
 * - `"error_session_expired"`
 * - `"error_server"`
 * - `"error_not_found"`
 *
 * If your app uses different naming conventions, you have two options:
 *
 * ### Option 1: Type-Safe Config (Recommended)
 * ```kotlin
 * val config = ErrorKeyConfig(
 *     sessionExpired = "auth_session_expired",
 *     server = "server_error_message",
 *     notFound = "resource_not_found"
 * )
 * val strategy = BuiltInStrategies.standard(
 *     stringKeyMapper = StringKeyMapper.fromConfig(config)
 * )
 * ```
 *
 * Benefits:
 * - Type-safe: Compile-time checking
 * - IDE support: Autocomplete and refactoring
 * - Discoverable: See all keys in one place
 *
 * ### Option 2: Map-Based (Flexible)
 * ```kotlin
 * val keyMapping = mapOf(
 *     "error_session_expired" to "auth_session_expired",
 *     "error_server" to "server_error_message"
 * )
 * val strategy = BuiltInStrategies.standard(
 *     stringKeyMapper = StringKeyMapper.fromMap(keyMapping)
 * )
 * ```
 *
 * See [ErrorKeyConfig] and [StringKeyMapper] for more examples.
 *
 * The rules of a strategy are tried in the order written: the first that matches decides.
 */
object BuiltInStrategies {
    /**
     * Standard strategy - balanced error handling (default).
     *
     * Rules:
     * - 401, 403 → CRITICAL + LOGOUT
     * - 500-599 (except 503) → HIGH + NONE
     * - 503 → LOW + RETRY
     * - 404 → MEDIUM + NONE
     * - 400, 422 → LOW + NONE
     * - Others → LOW + NONE
     *
     * Use when: Your app has standard error requirements
     *
     * @param stringKeyMapper Optional mapper to customize string resource keys.
     *                        Defaults to [StringKeyMapper.IDENTITY] (no mapping).
     */
    fun standard(stringKeyMapper: StringKeyMapper = StringKeyMapper.IDENTITY): RuleBasedStrategy =
        RuleBasedStrategy.create {
            // Authentication errors - highest priority
            rule {
                whenExactly(HttpCode.UNAUTHORIZED)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.SESSION_EXPIRED))
                describe("Unauthorized - force logout")
            }

            rule {
                whenExactly(HttpCode.FORBIDDEN)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.ACCESS_DENIED))
                describe("Forbidden - force logout")
            }

            // Retry-able errors
            rule {
                whenExactly(HttpCode.SERVICE_UNAVAILABLE)
                severity(ErrorSeverity.LOW)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.SERVICE_UNAVAILABLE))
                describe("Service unavailable - allow retry")
            }

            // Server errors - high severity
            rule {
                whenInRange(HttpCode.SERVER_ERRORS)
                severity(ErrorSeverity.HIGH)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.SERVER))
                describe("Server errors")
            }

            // Not found - medium severity
            rule {
                whenExactly(HttpCode.NOT_FOUND)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.NOT_FOUND))
                describe("Resource not found")
            }

            // Validation errors - low severity
            rule {
                whenExactly(HttpCode.BAD_REQUEST)
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.VALIDATION))
                describe("Bad request")
            }

            rule {
                whenExactly(HttpCode.UNPROCESSABLE)
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.VALIDATION))
                describe("Unprocessable entity")
            }

            // Parsing errors
            rule {
                whenException { it is kotlinx.serialization.SerializationException }
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.PARSING))
                describe("Data parsing error")
            }

            // Timeout errors
            rule {
                whenException {
                    it is io.ktor.client.plugins.HttpRequestTimeoutException ||
                        it is io.ktor.client.network.sockets.SocketTimeoutException ||
                        it?.message?.contains("Timeout", ignoreCase = true) == true
                }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.TIMEOUT))
                describe("Request timeout error")
            }

            // Connection / Offline errors
            rule {
                whenException {
                    (it != null) && (
                        // Class name check, not message: on the JVM, ConnectException's own
                        // message is typically just "Connection refused" — it never contains
                        // the class name itself, so a message-substring check never matched.
                        it::class.simpleName?.contains("ConnectException", ignoreCase = true) == true ||
                            it::class.simpleName?.contains("UnknownHostException", ignoreCase = true) == true ||
                            // iOS NSURLErrorNotConnectedToInternet
                            it.message?.contains("error -1009", ignoreCase = true) == true ||
                            it.message?.contains("No internet", ignoreCase = true) == true
                    )
                }
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.NETWORK_OFFLINE))
                describe("Disconnected / Offline error")
            }

            // Network errors (generic fallback for other network issues)
            rule {
                whenNull()
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.NETWORK))
                describe("General network error")
            }

            // Default fallback - lowest priority
            rule {
                whenCode { true } // Match everything
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.GENERIC_WITH_CODE))
                describe("Default fallback")
            }
        }

    /**
     * Strict strategy - treats most errors as high severity.
     *
     * Rules:
     * - 401, 403 → CRITICAL + LOGOUT
     * - All 4xx → HIGH + NONE
     * - All 5xx → CRITICAL + NONE
     * - Others → HIGH + NONE
     *
     * Use when:
     * - Financial apps requiring strict error handling
     * - Medical/healthcare apps
     * - Apps with sensitive data
     *
     * @param stringKeyMapper Optional mapper to customize string resource keys.
     *                        Defaults to [StringKeyMapper.IDENTITY] (no mapping).
     */
    fun strict(stringKeyMapper: StringKeyMapper = StringKeyMapper.IDENTITY): RuleBasedStrategy =
        RuleBasedStrategy.create {
            // FIX: 401 and 403 were merged into one rule sharing a single message key.
            // 401 = session expired (re-login may fix it).
            // 403 = access denied (re-login will NOT fix it — user lacks permission).
            // Callers need different copy for each case, so they must be separate rules.
            rule {
                whenExactly(HttpCode.UNAUTHORIZED)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.SESSION_EXPIRED))
                describe("Unauthorized - session expired, force logout")
            }

            rule {
                whenExactly(HttpCode.FORBIDDEN)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.ACCESS_DENIED))
                describe("Forbidden - access denied, force logout")
            }

            // Server errors - critical
            rule {
                whenInRange(HttpCode.SERVER_ERRORS)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.SERVER_CRITICAL))
            }

            // Client errors - high severity
            rule {
                whenInRange(HttpCode.CLIENT_ERRORS)
                severity(ErrorSeverity.HIGH)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.CLIENT))
            }

            // Network errors - critical
            rule {
                whenNull()
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.NETWORK_CRITICAL))
            }

            // Default - high severity
            rule {
                whenCode { true }
                severity(ErrorSeverity.HIGH)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.UNKNOWN))
            }
        }

    /**
     * Lenient strategy - treats most errors as low severity.
     *
     * Rules:
     * - 401 → MEDIUM + LOGOUT (softer than critical)
     * - All other errors → LOW + NONE
     * - Allow retries for common errors
     *
     * Use when:
     * - Social media apps (don't alarm users)
     * - Content browsing apps
     * - Apps where errors are expected/common
     *
     * @param stringKeyMapper Optional mapper to customize string resource keys.
     *                        Defaults to [StringKeyMapper.IDENTITY] (no mapping).
     */
    fun lenient(stringKeyMapper: StringKeyMapper = StringKeyMapper.IDENTITY): RuleBasedStrategy =
        RuleBasedStrategy.create {
            // Authentication - medium severity (less alarming)
            rule {
                whenExactly(HttpCode.UNAUTHORIZED)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.PLEASE_LOGIN))
            }

            // Service unavailable - allow retry
            rule {
                whenCode { it != null && it in HttpCode.OUTAGE }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.TRY_AGAIN))
            }

            // All other errors - low severity
            rule {
                whenCode { true }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.SOMETHING_WRONG))
            }
        }

    /**
     * Retry-focused strategy - emphasizes retry over other actions.
     *
     * Rules:
     * - Network errors → LOW + RETRY
     * - 5xx errors → MEDIUM + RETRY
     * - 408, 429 → LOW + RETRY
     * - 401 → CRITICAL + LOGOUT
     * - Others → LOW + NONE
     *
     * Use when:
     * - Offline-first apps
     * - Apps with flaky network conditions
     * - Background sync services
     *
     * @param stringKeyMapper Optional mapper to customize string resource keys.
     *                        Defaults to [StringKeyMapper.IDENTITY] (no mapping).
     */
    fun retryFocused(stringKeyMapper: StringKeyMapper = StringKeyMapper.IDENTITY): RuleBasedStrategy =
        RuleBasedStrategy.create {
            // Still need to logout on auth errors
            rule {
                whenExactly(HttpCode.UNAUTHORIZED)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.SESSION_EXPIRED))
            }

            // Network errors - allow retry
            rule {
                whenNull()
                severity(ErrorSeverity.LOW)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.NETWORK_RETRY))
            }

            // Server errors - allow retry
            rule {
                whenInRange(HttpCode.SERVER_ERRORS)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.SERVER_RETRY))
            }

            // Timeout & rate limit - allow retry
            rule {
                whenCode { it == HttpCode.TIMEOUT || it == HttpCode.TOO_MANY_REQUESTS }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.RETRY_LATER))
            }

            // Default - no retry
            rule {
                whenCode { true }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.GENERIC))
            }
        }

    /**
     * E-commerce strategy - tailored for shopping apps.
     *
     * Rules:
     * - 401 → CRITICAL + LOGOUT
     * - 402 → MEDIUM + OPEN_WEB (payment required)
     * - 409 → MEDIUM + NONE (conflict - item sold out)
     * - 410 → MEDIUM + NONE (gone - product discontinued)
     * - 422 → LOW + NONE (validation - invalid cart)
     * - 5xx → HIGH + RETRY
     * - Others → standard mapping
     *
     * @param paymentUrl URL to open when a 402 Payment Required response is received.
     *                   Required for [ErrorAction.OPEN_WEB] to navigate the user to the
     *                   payment page. Defaults to empty string (no-op navigation).
     * @param stringKeyMapper Optional mapper to customize string resource keys.
     *                        Defaults to [StringKeyMapper.IDENTITY] (no mapping).
     */
    // FIX: paymentUrl added — previously OPEN_WEB action had no actionData, so the
    // UI would attempt to open an empty URL. Callers must now pass the payment URL.
    fun ecommerce(
        paymentUrl: String = "",
        stringKeyMapper: StringKeyMapper = StringKeyMapper.IDENTITY
    ): RuleBasedStrategy =
        RuleBasedStrategy.create {
            // Authentication
            rule {
                whenExactly(HttpCode.UNAUTHORIZED)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.PLEASE_SIGNIN))
            }

            // Payment required — navigate to the payment page
            rule {
                whenExactly(HttpCode.PAYMENT_REQUIRED)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.OPEN_WEB)
                message(stringKeyMapper.map(DefaultErrorKeys.PAYMENT_REQUIRED))
                if (paymentUrl.isNotEmpty()) actionData(paymentUrl)
            }

            // Conflict - item not available
            rule {
                whenExactly(HttpCode.CONFLICT)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.ITEM_UNAVAILABLE))
            }

            // Gone - product discontinued
            rule {
                whenExactly(HttpCode.GONE)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.PRODUCT_DISCONTINUED))
            }

            // Validation - cart errors
            rule {
                whenExactly(HttpCode.UNPROCESSABLE)
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.CART_INVALID))
            }

            // Server errors - allow retry (checkout may still work)
            rule {
                whenInRange(HttpCode.SERVER_ERRORS)
                severity(ErrorSeverity.HIGH)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.CHECKOUT_FAILED_RETRY))
            }

            // Default
            rule {
                whenCode { true }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.GENERIC))
            }
        }
}
