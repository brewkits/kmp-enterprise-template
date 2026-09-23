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
 * - ✅ Type-safe: Compile-time checking
 * - ✅ IDE support: Autocomplete and refactoring
 * - ✅ Discoverable: See all keys in one place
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
                whenExactly(401)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.SESSION_EXPIRED))
                priority(100)
                describe("Unauthorized - force logout")
            }

            rule {
                whenExactly(403)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.ACCESS_DENIED))
                priority(100)
                describe("Forbidden - force logout")
            }

            // Retry-able errors
            rule {
                whenExactly(503)
                severity(ErrorSeverity.LOW)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.SERVICE_UNAVAILABLE))
                priority(90)
                describe("Service unavailable - allow retry")
            }

            // Server errors - high severity
            rule {
                whenInRange(500..599)
                severity(ErrorSeverity.HIGH)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.SERVER))
                priority(80)
                describe("Server errors")
            }

            // Not found - medium severity
            rule {
                whenExactly(404)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.NOT_FOUND))
                priority(70)
                describe("Resource not found")
            }

            // Validation errors - low severity
            rule {
                whenExactly(400)
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.VALIDATION))
                priority(60)
                describe("Bad request")
            }

            rule {
                whenExactly(422)
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.VALIDATION))
                priority(60)
                describe("Unprocessable entity")
            }

            // Parsing errors
            rule {
                whenException { it is kotlinx.serialization.SerializationException }
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.PARSING))
                priority(55)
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
                priority(55)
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
                            it.message?.contains("error -1009", ignoreCase = true) == true || // iOS NSURLErrorNotConnectedToInternet
                            it.message?.contains("No internet", ignoreCase = true) == true
                    )
                }
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.NETWORK_OFFLINE))
                priority(52)
                describe("Disconnected / Offline error")
            }

            // Network errors (generic fallback for other network issues)
            rule {
                whenNull()
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.NETWORK))
                priority(50)
                describe("General network error")
            }

            // Default fallback - lowest priority
            rule {
                whenCode { true } // Match everything
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.GENERIC_WITH_CODE))
                priority(0)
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
                whenExactly(401)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.SESSION_EXPIRED))
                priority(101)
                describe("Unauthorized - session expired, force logout")
            }

            rule {
                whenExactly(403)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.ACCESS_DENIED))
                priority(100)
                describe("Forbidden - access denied, force logout")
            }

            // Server errors - critical
            rule {
                whenInRange(500..599)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.SERVER_CRITICAL))
                priority(90)
            }

            // Client errors - high severity
            rule {
                whenInRange(400..499)
                severity(ErrorSeverity.HIGH)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.CLIENT))
                priority(80)
            }

            // Network errors - critical
            rule {
                whenNull()
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.NETWORK_CRITICAL))
                priority(70)
            }

            // Default - high severity
            rule {
                whenCode { true }
                severity(ErrorSeverity.HIGH)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.UNKNOWN))
                priority(0)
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
                whenExactly(401)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.PLEASE_LOGIN))
                priority(100)
            }

            // Service unavailable - allow retry
            rule {
                whenCode { it == 503 || it in 500..502 }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.TRY_AGAIN))
                priority(90)
            }

            // All other errors - low severity
            rule {
                whenCode { true }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.SOMETHING_WRONG))
                priority(0)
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
                whenExactly(401)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.SESSION_EXPIRED))
                priority(100)
            }

            // Network errors - allow retry
            rule {
                whenNull()
                severity(ErrorSeverity.LOW)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.NETWORK_RETRY))
                priority(95)
            }

            // Server errors - allow retry
            rule {
                whenInRange(500..599)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.SERVER_RETRY))
                priority(90)
            }

            // Timeout & rate limit - allow retry
            rule {
                whenCode { it == 408 || it == 429 }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.RETRY_LATER))
                priority(85)
            }

            // Default - no retry
            rule {
                whenCode { true }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.GENERIC))
                priority(0)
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
                whenExactly(401)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message(stringKeyMapper.map(DefaultErrorKeys.PLEASE_SIGNIN))
                priority(100)
            }

            // Payment required — navigate to the payment page
            rule {
                whenExactly(402)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.OPEN_WEB)
                message(stringKeyMapper.map(DefaultErrorKeys.PAYMENT_REQUIRED))
                if (paymentUrl.isNotEmpty()) actionData(paymentUrl)
                priority(95)
            }

            // Conflict - item not available
            rule {
                whenExactly(409)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.ITEM_UNAVAILABLE))
                priority(90)
            }

            // Gone - product discontinued
            rule {
                whenExactly(410)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.PRODUCT_DISCONTINUED))
                priority(90)
            }

            // Validation - cart errors
            rule {
                whenExactly(422)
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.CART_INVALID))
                priority(85)
            }

            // Server errors - allow retry (checkout may still work)
            rule {
                whenInRange(500..599)
                severity(ErrorSeverity.HIGH)
                action(ErrorAction.RETRY)
                message(stringKeyMapper.map(DefaultErrorKeys.CHECKOUT_FAILED_RETRY))
                priority(80)
            }

            // Default
            rule {
                whenCode { true }
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message(stringKeyMapper.map(DefaultErrorKeys.GENERIC))
                priority(0)
            }
        }
}
