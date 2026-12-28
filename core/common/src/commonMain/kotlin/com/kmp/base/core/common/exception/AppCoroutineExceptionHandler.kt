package com.kmp.base.core.common.exception

import com.kmp.base.core.logger.catching
import kotlinx.coroutines.CoroutineExceptionHandler
import com.kmp.base.core.logger.AppLogger

/**
 * Global Coroutine Exception Handler for the SuperApp Platform.
 * Prevents Coroutine crashes from bubbling up to the Main Thread and killing the process.
 *
 * **Singleton:** Use [AppCoroutineExceptionHandler.handler] directly — do NOT call [create()].
 * Allocating a new object per `viewModelScope.launch` call is wasteful and unnecessary.
 *
 * Usage:
 * ```kotlin
 * viewModelScope.launch(AppCoroutineExceptionHandler.handler) { ... }
 * ```
 */
object AppCoroutineExceptionHandler {
    /**
     * Singleton handler instance. Safe to share across all coroutines — it has no mutable state.
     */
    val handler: CoroutineExceptionHandler = CoroutineExceptionHandler { _, exception ->
        AppLogger.e("CRITICAL", "Caught unhandled coroutine exception: ${exception.message}", exception)
        catching {
            val globalErrorManager = org.koin.mp.KoinPlatform
                .getKoin()
                .get<com.kmp.base.core.common.error.GlobalErrorManager>()
            val apiError = com.kmp.base.core.error.model.ApiError(
                messageKey = "error_critical_crash",
                // No exception.message: it is internal detail (SQL, URLs, class names) and is
                // not localised. The full exception is in the log entry above.
                severity = com.kmp.base.core.error.model.ErrorSeverity.HIGH,
                action = com.kmp.base.core.error.model.ErrorAction.NONE
            )
            globalErrorManager.emitError(apiError)
        }.onFailure { AppLogger.e("CRITICAL", "Failed to emit error to GlobalErrorManager", it) }
    }

    /**
     * @deprecated Use [handler] directly. This method exists for source compatibility only
     * and will be removed in a future version.
     */
    @Deprecated(
        message = "Allocates a new object on every call. Use AppCoroutineExceptionHandler.handler instead.",
        replaceWith = ReplaceWith("AppCoroutineExceptionHandler.handler")
    )
    fun create(): CoroutineExceptionHandler = handler
}
