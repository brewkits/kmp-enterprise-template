package com.kmp.base.core.error.strategy

import com.kmp.base.core.error.internal.DefaultErrorKeys
import com.kmp.base.core.error.model.ErrorKeyConfig

/**
 * Interface for mapping default string resource keys to custom keys.
 *
 * This allows apps to use different naming conventions for error message keys
 * without modifying the built-in strategies.
 *
 * ## Problem This Solves
 *
 * Built-in strategies use default keys like:
 * - `"error_session_expired"`
 * - `"error_server"`
 * - `"error_not_found"`
 *
 * But your app might use different conventions like:
 * - `"session_expired_message"`
 * - `"server_error"`
 * - `"resource_not_found"`
 *
 * ## Usage
 *
 * ### Example 1: Type-Safe Config (Recommended)
 * ```kotlin
 * val config = ErrorKeyConfig(
 *     sessionExpired = "auth.session_expired",
 *     serverError = "errors.server_error",
 *     notFound = "errors.not_found"
 * )
 *
 * val mapper = StringKeyMapper.fromConfig(config)
 * val strategy = BuiltInStrategies.standard(stringKeyMapper = mapper)
 * ```
 *
 * ### Example 2: Simple Map-Based Mapping
 * ```kotlin
 * val keyMapping = mapOf(
 *     "error_session_expired" to "auth.session_expired",
 *     "error_server" to "errors.server_error",
 *     "error_not_found" to "errors.not_found"
 * )
 *
 * val mapper = StringKeyMapper.fromMap(keyMapping)
 * val strategy = BuiltInStrategies.standard(stringKeyMapper = mapper)
 * ```
 *
 * ### Example 2: Prefix-Based Mapping
 * ```kotlin
 * // Converts "error_xxx" to "msg.error.xxx"
 * val mapper = StringKeyMapper.withPrefix("msg.error.")
 * val strategy = BuiltInStrategies.standard(stringKeyMapper = mapper)
 * ```
 *
 * ### Example 3: Custom Logic
 * ```kotlin
 * val mapper = object : StringKeyMapper {
 *     override fun map(defaultKey: String): String {
 *         // Remove "error_" prefix and convert to snake_case
 *         return defaultKey.removePrefix("error_")
 *             .replace("_", ".")
 *             .let { "errors.$it" }
 *     }
 * }
 * ```
 *
 * ### Example 4: No Mapping (Use Defaults)
 * ```kotlin
 * val mapper = StringKeyMapper.IDENTITY  // Returns keys as-is
 * val strategy = BuiltInStrategies.standard(stringKeyMapper = mapper)
 * ```
 */
fun interface StringKeyMapper {
    /**
     * Maps a default string key to a custom key.
     *
     * @param defaultKey The default key from built-in strategies (e.g., "error_session_expired")
     * @return The mapped key to use in your app's strings.xml (e.g., "auth.session_expired")
     */
    fun map(defaultKey: String): String

    companion object {
        /**
         * Identity mapper - returns keys unchanged.
         *
         * Use this when your app uses the same keys as the built-in strategies.
         */
        val IDENTITY = StringKeyMapper { it }

        /**
         * Creates a mapper from type-safe [ErrorKeyConfig].
         *
         * **RECOMMENDED:** This is the preferred way to configure error keys.
         *
         * Benefits:
         * - ✅ Type-safe: Compile-time checking
         * - ✅ IDE support: Autocomplete and refactoring
         * - ✅ Discoverable: See all available keys in one place
         *
         * Example:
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
         * @see ErrorKeyConfig for all available keys and their defaults
         */
        fun fromConfig(config: ErrorKeyConfig): StringKeyMapper {
            // Build comprehensive mapping from ErrorKeyConfig
            val mappings = buildMap<String, String> {
                // Authentication errors
                put(DefaultErrorKeys.SESSION_EXPIRED, config.sessionExpired)
                put(DefaultErrorKeys.ACCESS_DENIED, config.accessDenied)
                put(DefaultErrorKeys.AUTH, config.auth)
                put(DefaultErrorKeys.PLEASE_LOGIN, config.pleaseLogin)
                put(DefaultErrorKeys.PLEASE_SIGNIN, config.pleaseSignin)

                // Server errors
                put(DefaultErrorKeys.SERVER, config.server)
                put(DefaultErrorKeys.SERVICE_UNAVAILABLE, config.serviceUnavailable)
                put(DefaultErrorKeys.SERVER_CRITICAL, config.serverCritical)
                put(DefaultErrorKeys.SERVER_RETRY, config.serverRetry)
                put(DefaultErrorKeys.CHECKOUT_FAILED_RETRY, config.checkoutFailedRetry)

                // Client errors
                put(DefaultErrorKeys.NOT_FOUND, config.notFound)
                put(DefaultErrorKeys.VALIDATION, config.validation)
                put(DefaultErrorKeys.CLIENT, config.client)
                put(DefaultErrorKeys.PAYMENT_REQUIRED, config.paymentRequired)
                put(DefaultErrorKeys.ITEM_UNAVAILABLE, config.itemUnavailable)
                put(DefaultErrorKeys.PRODUCT_DISCONTINUED, config.productDiscontinued)
                put(DefaultErrorKeys.CART_INVALID, config.cartInvalid)
                put(DefaultErrorKeys.RETRY_LATER, config.retryLater)

                // Network errors
                put(DefaultErrorKeys.NETWORK, config.network)
                put(DefaultErrorKeys.NETWORK_CRITICAL, config.networkCritical)
                put(DefaultErrorKeys.NETWORK_RETRY, config.networkRetry)

                // Fallback errors
                put(DefaultErrorKeys.UNKNOWN, config.unknown)
                put(DefaultErrorKeys.GENERIC_WITH_CODE, config.genericWithCode)
                put(DefaultErrorKeys.GENERIC, config.generic)
                put(DefaultErrorKeys.TRY_AGAIN, config.tryAgain)
                put(DefaultErrorKeys.SOMETHING_WRONG, config.somethingWrong)
            }

            return fromMap(mappings)
        }

        /**
         * Creates a mapper from a Map of key mappings.
         *
         * Keys not in the map are returned unchanged.
         *
         * Example:
         * ```kotlin
         * val mapper = StringKeyMapper.fromMap(mapOf(
         *     "error_server" to "server_error_message",
         *     "error_network" to "network_error_message"
         * ))
         * ```
         */
        fun fromMap(mappings: Map<String, String>): StringKeyMapper {
            return StringKeyMapper { defaultKey ->
                mappings[defaultKey] ?: defaultKey
            }
        }

        /**
         * Creates a mapper that adds a prefix to all keys.
         *
         * Example:
         * ```kotlin
         * val mapper = StringKeyMapper.withPrefix("msg.errors.")
         * // "error_server" -> "msg.errors.error_server"
         * ```
         */
        fun withPrefix(prefix: String): StringKeyMapper {
            return StringKeyMapper { defaultKey ->
                "$prefix$defaultKey"
            }
        }

        /**
         * Creates a mapper that replaces a prefix.
         *
         * Example:
         * ```kotlin
         * val mapper = StringKeyMapper.replacePrefix("error_", "msg_")
         * // "error_server" -> "msg_server"
         * // "network_error" -> "network_error" (no change)
         * ```
         */
        fun replacePrefix(
            oldPrefix: String,
            newPrefix: String
        ): StringKeyMapper {
            return StringKeyMapper { defaultKey ->
                if (defaultKey.startsWith(oldPrefix)) {
                    defaultKey.replaceFirst(oldPrefix, newPrefix)
                } else {
                    defaultKey
                }
            }
        }

        /**
         * Creates a mapper that removes a prefix.
         *
         * Example:
         * ```kotlin
         * val mapper = StringKeyMapper.removePrefix("error_")
         * // "error_server" -> "server"
         * ```
         */
        fun removePrefix(prefix: String): StringKeyMapper {
            return StringKeyMapper { defaultKey ->
                defaultKey.removePrefix(prefix)
            }
        }

        /**
         * Creates a mapper that adds a suffix to all keys.
         *
         * Example:
         * ```kotlin
         * val mapper = StringKeyMapper.withSuffix("_message")
         * // "error_server" -> "error_server_message"
         * ```
         */
        fun withSuffix(suffix: String): StringKeyMapper {
            return StringKeyMapper { defaultKey ->
                "$defaultKey$suffix"
            }
        }

        /**
         * Chains multiple mappers together.
         *
         * Mappers are applied in order.
         *
         * Example:
         * ```kotlin
         * val mapper = StringKeyMapper.chain(
         *     StringKeyMapper.removePrefix("error_"),
         *     StringKeyMapper.withPrefix("msg."),
         *     StringKeyMapper.withSuffix("_text")
         * )
         * // "error_server" -> "server" -> "msg.server" -> "msg.server_text"
         * ```
         */
        fun chain(vararg mappers: StringKeyMapper): StringKeyMapper {
            return StringKeyMapper { defaultKey ->
                mappers.fold(defaultKey) { key, mapper ->
                    mapper.map(key)
                }
            }
        }
    }
}
