package com.kmp.base.data.error

import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.error.strategy.BuiltInStrategies
import com.kmp.base.core.network.Environment

/**
 * App-specific error normalizer for custom business logic.
 * This is where project-specific error handling goes.
 */
class AppErrorNormalizer(
    private val environment: Environment
) : ErrorNormalizer {
    private val delegate = ConfigurableErrorNormalizer(
        strategy = BuiltInStrategies.standard()
    )

    override fun normalize(
        httpStatusCode: Int?,
        apiError: ApiError?,
        throwable: Throwable?
    ): ApiError {
        // 0. Respect Level 3 errors from BE: if backend explicitly set both severity and
        // a non-NONE action, trust its classification and skip all local mapping.
        if (apiError?.severity != null && apiError.action != ErrorAction.NONE) {
            return apiError
        }

        val code = apiError?.code
        return when (code) {
            "1020" -> ApiError(
                code = "1020",
                messageKey = "error.insufficient_balance",
                severity = ErrorSeverity.MEDIUM,
                // No screen handles this yet, so no action button is offered.
                action = ErrorAction.NONE
            )

            "2001" -> ApiError(
                code = "2001",
                messageKey = "error.verification_required",
                severity = ErrorSeverity.HIGH,
                // No screen handles this yet, so no action button is offered.
                action = ErrorAction.NONE
            )

            "9999" -> ApiError(
                code = "9999",
                messageKey = "error.update_required",
                severity = ErrorSeverity.CRITICAL,
                action = ErrorAction.OPEN_WEB,
                actionData = if (environment.isAndroid) environment.playStoreUrl else environment.appStoreUrl
            )

            else -> delegate.normalize(httpStatusCode, apiError, throwable)
        }
    }
}
