package com.kmp.base.core.error.normalizer

import com.kmp.base.core.error.internal.DefaultErrorKeys
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity
import com.kmp.base.core.error.strategy.BuiltInStrategies
import com.kmp.base.core.error.strategy.ErrorMappingStrategy

/**
 * Configurable error normalizer using pluggable mapping strategies.
 *
 * Optimized to minimize object allocations and ensure high reliability.
 *
 * @param strategy Error mapping strategy to use. Defaults to [BuiltInStrategies.standard].
 */
class ConfigurableErrorNormalizer(
    private val strategy: ErrorMappingStrategy = BuiltInStrategies.standard()
) : ErrorNormalizer {
    override fun normalize(
        httpStatusCode: Int?,
        apiError: ApiError?,
        throwable: Throwable?
    ): ApiError {
        // 1. Initial state
        val sourceError = apiError ?: ApiError(code = httpStatusCode?.toString())

        // 2. Map missing or default values from strategy
        // We only copy ONCE at the end to improve performance on Kotlin/Native

        val mappedMessageKey = if (sourceError.messageKey.isNullOrBlank()) {
            strategy.mapMessageKey(httpStatusCode, apiError, throwable)
                ?: DefaultErrorKeys.GENERIC // Absolute fallback to avoid NPE in UI
        } else {
            sourceError.messageKey
        }

        // Null means the backend did not specify a severity; only then is the strategy consulted. A
        // LOW the backend chose on purpose is kept.
        val mappedSeverity: ErrorSeverity = if (sourceError.severity == null) {
            strategy.mapSeverity(httpStatusCode, apiError, throwable) ?: ErrorSeverity.LOW
        } else {
            sourceError.severity
        }

        val mappedAction = if (sourceError.action == ErrorAction.NONE) {
            strategy.mapAction(httpStatusCode, apiError, throwable)
        } else {
            sourceError.action
        }

        // Use strategy's actionData as fallback when backend didn't supply one.
        // This allows strategies (e.g. ecommerce 402 OPEN_WEB) to provide a default URL.
        val mappedActionData = sourceError.actionData
            ?: strategy.mapActionData(httpStatusCode, apiError, throwable)

        // 3. Final assembly - Single allocation
        return sourceError.copy(
            messageKey = mappedMessageKey,
            severity = mappedSeverity,
            action = mappedAction,
            actionData = mappedActionData
        )
    }
}
