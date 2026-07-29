package com.kmp.base.core.common.error

import com.kmp.base.core.error.model.ApiError
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * A central, non-UI dependent bus for propagating global errors.
 *
 * This allows background services (like SyncWorkers or Repositories) to signal
 * errors even when no specific feature UI is active.
 *
 * Uses a buffered [Channel] to ensure events are never lost if they are emitted
 * before the UI starts collecting.
 */
class GlobalErrorManager {
    private val _errors = Channel<ApiError>(capacity = Channel.BUFFERED)
    val errors: Flow<ApiError> = _errors.receiveAsFlow()

    fun emitError(error: ApiError) {
        _errors.trySend(error)
    }
}
