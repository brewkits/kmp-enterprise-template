package com.kmp.base.core.error.strategy

import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity

/** How an error is shown and what it triggers. */
data class ErrorOutcome(
    val severity: ErrorSeverity,
    val action: ErrorAction,
    /** i18n key of the message. */
    val messageKey: String,
    /** A URL for OPEN_WEB, a link for DEEP_LINK; the backend's own actionData when null. */
    val actionData: String? = null,
)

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
 *     outcome = ErrorOutcome(ErrorSeverity.CRITICAL, ErrorAction.LOGOUT, "error_session_expired")
 * )
 *
 * // Map custom business error code
 * ErrorMappingRule(
 *     condition = { _, apiError -> apiError?.code == "1020" },
 *     outcome = ErrorOutcome(ErrorSeverity.HIGH, ErrorAction.DEEP_LINK, "error_insufficient_balance")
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
    /** What happens when the condition matches. */
    val outcome: ErrorOutcome,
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
    private var condition: ((Int?, ApiError?, Throwable?) -> Boolean)? = null
    private var severity: ErrorSeverity = ErrorSeverity.LOW
    private var action: ErrorAction = ErrorAction.NONE
    private var messageKey: String = "error_generic"
    private var actionData: String? = null
    private var priority: Int = 0
    private var description: String = ""

    fun whenCondition(predicate: (Int?, ApiError?, Throwable?) -> Boolean) {
        condition = predicate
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

    fun build(): ErrorMappingRule =
        ErrorMappingRule(
            condition = requireNotNull(condition) { "Condition must be set" },
            outcome = ErrorOutcome(severity, action, messageKey, actionData),
            priority = priority,
            description = description
        )
}

/**
 * DSL function for creating error mapping rules.
 */
fun errorRule(block: ErrorMappingRuleBuilder.() -> Unit): ErrorMappingRule {
    val builder = ErrorMappingRuleBuilder()
    return builder.apply(block).build()
}

fun ErrorMappingRuleBuilder.whenCode(predicate: (Int?) -> Boolean) {
    whenCondition { httpCode, _, _ -> predicate(httpCode) }
}

fun ErrorMappingRuleBuilder.whenApiCode(code: String) {
    whenCondition { _, apiError, _ -> apiError?.code == code }
}

fun ErrorMappingRuleBuilder.whenExactly(code: Int) {
    whenCondition { httpCode, _, _ -> httpCode == code }
}

fun ErrorMappingRuleBuilder.whenInRange(range: IntRange) {
    whenCondition { httpCode, _, _ -> httpCode != null && httpCode in range }
}

fun ErrorMappingRuleBuilder.whenNull() {
    whenCondition { httpCode, _, _ -> httpCode == null }
}

fun ErrorMappingRuleBuilder.whenException(predicate: (Throwable?) -> Boolean) {
    whenCondition { _, _, throwable -> predicate(throwable) }
}

inline fun <reified T : Throwable> ErrorMappingRuleBuilder.whenExceptionType() {
    whenCondition { _, _, throwable -> throwable is T }
}
