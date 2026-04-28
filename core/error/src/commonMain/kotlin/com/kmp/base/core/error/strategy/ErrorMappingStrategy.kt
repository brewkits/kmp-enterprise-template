package com.kmp.base.core.error.strategy

import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity

/**
 * Strategy for mapping HTTP status codes to error severity and actions.
 *
 * This interface allows different error mapping strategies:
 * - **StandardStrategy** - Default HTTP mapping (current behavior)
 * - **StrictStrategy** - Treat most errors as HIGH/CRITICAL
 * - **LenientStrategy** - Treat most errors as LOW severity
 * - **RuleBasedStrategy** - Custom rules defined by user
 * - **RemoteConfigStrategy** - Rules from remote config
 *
 * Example:
 * ```kotlin
 * // Use built-in strategy
 * val normalizer = ConfigurableErrorNormalizer(StandardStrategy())
 *
 * // Use custom rules
 * val customStrategy = RuleBasedStrategy(myCustomRules)
 * val normalizer = ConfigurableErrorNormalizer(customStrategy)
 * ```
 */
interface ErrorMappingStrategy {
    /**
     * Maps HTTP status code to error severity.
     *
     * @param httpCode HTTP status code (null for network errors)
     * @param apiError Parsed API error (may be null)
     * @param throwable Underlying exception (may be null)
     * @return Appropriate severity level
     */
    fun mapSeverity(
        httpCode: Int?,
        apiError: ApiError?,
        throwable: Throwable? = null
    ): ErrorSeverity

    /**
     * Maps HTTP status code to error action.
     *
     * @param httpCode HTTP status code (null for network errors)
     * @param apiError Parsed API error (may be null)
     * @param throwable Underlying exception (may be null)
     * @return Appropriate action to take
     */
    fun mapAction(
        httpCode: Int?,
        apiError: ApiError?,
        throwable: Throwable? = null
    ): ErrorAction

    /**
     * Maps HTTP status code to message key.
     *
     * @param httpCode HTTP status code (null for network errors)
     * @param apiError Parsed API error (may be null)
     * @param throwable Underlying exception (may be null)
     * @return i18n message key
     */
    fun mapMessageKey(
        httpCode: Int?,
        apiError: ApiError?,
        throwable: Throwable? = null
    ): String

    /**
     * Maps HTTP status code to action data (e.g. URL for OPEN_WEB, deep link for DEEP_LINK).
     * Returns null if this strategy has no actionData for the matched rule.
     */
    fun mapActionData(
        httpCode: Int?,
        apiError: ApiError?,
        throwable: Throwable? = null
    ): String? = null
}

/**
 * Rule-based error mapping strategy.
 *
 * Uses a list of rules to determine severity, action, and message.
 * Rules are checked in priority order (highest first).
 * First matching rule wins.
 *
 * Example:
 * ```kotlin
 * val rules = listOf(
 *     errorRule {
 *         whenExactly(401)
 *         severity(ErrorSeverity.CRITICAL)
 *         action(ErrorAction.LOGOUT)
 *         message("error_session_expired")
 *         priority(100)
 *     },
 *     errorRule {
 *         whenInRange(500..599)
 *         severity(ErrorSeverity.HIGH)
 *         action(ErrorAction.NONE)
 *         message("error_server")
 *     }
 * )
 *
 * val strategy = RuleBasedStrategy(rules)
 * ```
 */
class RuleBasedStrategy(
    rules: List<ErrorMappingRule>
) : ErrorMappingStrategy {
    // Sort rules by priority (highest first)
    private val sortedRules = rules.sortedByDescending { it.priority }

    override fun mapSeverity(
        httpCode: Int?,
        apiError: ApiError?,
        throwable: Throwable?
    ): ErrorSeverity {
        return findMatchingRule(httpCode, apiError, throwable)?.severity ?: ErrorSeverity.LOW
    }

    override fun mapAction(
        httpCode: Int?,
        apiError: ApiError?,
        throwable: Throwable?
    ): ErrorAction {
        return findMatchingRule(httpCode, apiError, throwable)?.action ?: ErrorAction.NONE
    }

    override fun mapMessageKey(
        httpCode: Int?,
        apiError: ApiError?,
        throwable: Throwable?
    ): String {
        return findMatchingRule(httpCode, apiError, throwable)?.messageKey ?: "error_unknown"
    }

    override fun mapActionData(
        httpCode: Int?,
        apiError: ApiError?,
        throwable: Throwable?
    ): String? {
        return findMatchingRule(httpCode, apiError, throwable)?.actionData
    }

    private fun findMatchingRule(
        httpCode: Int?,
        apiError: ApiError?,
        throwable: Throwable?
    ): ErrorMappingRule? {
        return sortedRules.firstOrNull { it.matches(httpCode, apiError, throwable) }
    }

    companion object {
        /**
         * Creates a strategy from a DSL block.
         *
         * Example:
         * ```kotlin
         * val strategy = RuleBasedStrategy.create {
         *     rule {
         *         whenExactly(401)
         *         severity(ErrorSeverity.CRITICAL)
         *         action(ErrorAction.LOGOUT)
         *         message("error_session_expired")
         *     }
         *     rule {
         *         whenInRange(500..599)
         *         severity(ErrorSeverity.HIGH)
         *         action(ErrorAction.NONE)
         *         message("error_server")
         *     }
         * }
         * ```
         */
        fun create(block: RuleSetBuilder.() -> Unit): RuleBasedStrategy {
            val builder = RuleSetBuilder()
            builder.apply(block)
            return RuleBasedStrategy(builder.build())
        }
    }
}

/**
 * Builder for creating a set of error mapping rules.
 */
class RuleSetBuilder {
    private val rules = mutableListOf<ErrorMappingRule>()

    fun rule(block: ErrorMappingRuleBuilder.() -> Unit) {
        rules.add(errorRule(block))
    }

    fun addRule(rule: ErrorMappingRule) {
        rules.add(rule)
    }

    fun build(): List<ErrorMappingRule> = rules.toList()
}
