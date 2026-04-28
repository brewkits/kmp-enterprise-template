package com.kmp.base.core.error.strategy

import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity

/**
 * Represents a single error mapping rule.
 *
 * Rules define how to map error conditions to severity, action, and message.
 *
 * Example:
 * ```kotlin
 * // Map 401 to CRITICAL severity + LOGOUT action
 * ErrorMappingRule(
 *     condition = { httpCode, apiError -> httpCode == 401 },
 *     severity = ErrorSeverity.CRITICAL,
 *     action = ErrorAction.LOGOUT,
 *     messageKey = "error_session_expired"
 * )
 *
 * // Map custom business error code
 * ErrorMappingRule(
 *     condition = { _, apiError -> apiError?.code == "1020" },
 *     severity = ErrorSeverity.HIGH,
 *     action = ErrorAction.DEEP_LINK,
 *     messageKey = "error_insufficient_balance"
 * )
 * ```
 */
// FIX: was `data class` — data classes with lambda fields have broken equals/hashCode/copy
// because lambda equality is reference-based. Two rules with identical logic but
// different lambda instances would never compare equal. Use a plain class instead.
class ErrorMappingRule(
    /**
     * Condition to match error code.
     * Returns true if this rule should be applied.
     */
    val condition: (Int?, ApiError?, Throwable?) -> Boolean,
    /**
     * Severity to assign when condition matches.
     */
    val severity: ErrorSeverity,
    /**
     * Action to trigger when condition matches.
     */
    val action: ErrorAction,
    /**
     * i18n message key for this error.
     */
    val messageKey: String,
    /**
     * Optional data for the action (e.g. URL for OPEN_WEB, deep link for DEEP_LINK).
     * Falls back to the backend-provided actionData when null.
     */
    val actionData: String? = null,
    /**
     * Optional priority for rule ordering.
     * Higher priority rules are checked first.
     * Default: 0
     */
    val priority: Int = 0,
    /**
     * Optional description for debugging/documentation.
     */
    val description: String = ""
) {
    /**
     * Checks if this rule matches the given HTTP status code and API error.
     */
    fun matches(
        httpCode: Int?,
        apiError: ApiError?,
        throwable: Throwable?
    ): Boolean = condition(httpCode, apiError, throwable)
}

/**
 * Builder for creating error mapping rules with a fluent API.
 *
 * Example:
 * ```kotlin
 * val rule = errorRule {
 *     whenCode { it == 401 }
 *     severity = ErrorSeverity.CRITICAL
 *     action = ErrorAction.LOGOUT
 *     message = "error_session_expired"
 *     priority = 100
 *     describe("Force logout on 401")
 * }
 * ```
 */
class ErrorMappingRuleBuilder {
    @PublishedApi
    internal var condition: ((Int?, ApiError?, Throwable?) -> Boolean)? = null
    private var severity: ErrorSeverity = ErrorSeverity.LOW
    private var action: ErrorAction = ErrorAction.NONE
    private var messageKey: String = "error_generic"
    private var actionData: String? = null
    private var priority: Int = 0
    private var description: String = ""

    fun whenCondition(predicate: (Int?, ApiError?, Throwable?) -> Boolean) {
        condition = predicate
    }

    fun whenCode(predicate: (Int?) -> Boolean) {
        condition = { httpCode, _, _ -> predicate(httpCode) }
    }

    fun whenApiCode(code: String) {
        condition = { _, apiError, _ -> apiError?.code == code }
    }

    fun whenExactly(code: Int) {
        condition = { httpCode, _, _ -> httpCode == code }
    }

    fun whenInRange(range: IntRange) {
        condition = { httpCode, _, _ -> httpCode != null && httpCode in range }
    }

    fun whenNull() {
        condition = { httpCode, _, _ -> httpCode == null }
    }

    fun whenException(predicate: (Throwable?) -> Boolean) {
        condition = { _, _, throwable -> predicate(throwable) }
    }

    inline fun <reified T : Throwable> whenExceptionType() {
        condition = { _, _, throwable -> throwable is T }
    }

    fun severity(value: ErrorSeverity) {
        severity = value
    }

    fun action(value: ErrorAction) {
        action = value
    }

    fun message(key: String) {
        messageKey = key
    }

    fun actionData(value: String) {
        actionData = value
    }

    fun priority(value: Int) {
        priority = value
    }

    fun describe(text: String) {
        description = text
    }

    fun build(): ErrorMappingRule {
        requireNotNull(condition) { "Condition must be set" }
        return ErrorMappingRule(
            condition = condition!!,
            severity = severity,
            action = action,
            messageKey = messageKey,
            actionData = actionData,
            priority = priority,
            description = description
        )
    }
}

/**
 * DSL function for creating error mapping rules.
 */
fun errorRule(block: ErrorMappingRuleBuilder.() -> Unit): ErrorMappingRule {
    return ErrorMappingRuleBuilder().apply(block).build()
}
