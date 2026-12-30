package com.kmp.base.core.common.error

import com.kmp.base.core.common.util.EventQueue
import com.kmp.base.core.error.model.ApiError
import kotlinx.coroutines.flow.Flow

/**
 * A central, non-UI dependent bus for propagating global errors.
 *
 * This allows background services (like SyncWorkers or Repositories) to signal
 * errors even when no specific feature UI is active.
 *
 * An error raised before the UI starts collecting waits in an [EventQueue].
 */
class GlobalErrorManager {
    private val _errors = EventQueue<ApiError>()
    val errors: Flow<ApiError> = _errors.events

    fun emitError(error: ApiError) {
        _errors.send(error)
    }
}
