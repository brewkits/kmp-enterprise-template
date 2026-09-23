package com.kmp.base.core.common.model

import com.kmp.base.core.error.model.ApiError

/**
 * Enhanced DataResult that carries ApiError metadata for global handling
 */
sealed class DataResult<out T> {
    data class Success<out V>(
        val data: V
    ) : DataResult<V>()

    data class Error(
        val apiError: ApiError
    ) : DataResult<Nothing>()

    data object Loading : DataResult<Nothing>()

    override fun toString(): String =
        when (this) {
            is Success<*> -> "Success[data=$data]"
            is Error -> "Error[apiError=$apiError]"
            is Loading -> "Loading"
        }
}
