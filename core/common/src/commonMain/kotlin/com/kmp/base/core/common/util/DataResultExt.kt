package com.kmp.base.core.common.util

import com.kmp.base.core.common.model.DataResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart

/**
 * Extension to handle DataResult in a more concise way in ViewModels.
 * Made inline to support suspend functions inside lambdas.
 */
inline fun <T> DataResult<T>.onSuccess(action: (T) -> Unit): DataResult<T> {
    if (this is DataResult.Success) action(data)
    return this
}

inline fun <T> DataResult<T>.onError(action: (com.kmp.base.core.error.model.ApiError) -> Unit): DataResult<T> {
    if (this is DataResult.Error) action(apiError)
    return this
}

/**
 * Helper for Flow<DataResult> to handle loading state and results.
 * WARNING: Ensure this flow is collected on the Main/UI thread if callbacks modify UI.
 */
fun <T> Flow<DataResult<T>>.asUiState(
    onLoading: (Boolean) -> Unit,
    onSuccess: (T) -> Unit,
    onError: (com.kmp.base.core.error.model.ApiError) -> Unit
): Flow<DataResult<T>> =
    this
        .onStart { onLoading(true) }
        .onEach { result ->
            onLoading(false)
            when (result) {
                is DataResult.Success<T> -> onSuccess(result.data)
                is DataResult.Error -> onError(result.apiError)
                is DataResult.Loading -> onLoading(true)
            }
        }
