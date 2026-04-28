package com.kmp.base.core.common.error

import com.kmp.base.core.error.model.ApiError
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * A central, non-UI dependent bus for propagating global errors.
 *
 * This allows background services (like SyncWorkers or Repositories) to signal
 * errors even when no specific feature UI is active.
 */
class GlobalErrorManager {
    private val _errors = MutableSharedFlow<ApiError>(extraBufferCapacity = 5)
    val errors: SharedFlow<ApiError> = _errors.asSharedFlow()

    fun emitError(error: ApiError) {
        _errors.tryEmit(error)
    }
}
