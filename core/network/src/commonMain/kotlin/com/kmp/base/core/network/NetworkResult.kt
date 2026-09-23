package com.kmp.base.core.network

import com.kmp.base.core.error.model.ApiError

sealed class NetworkResult<out T> {
    data class Success<out T>(
        val data: T?
    ) : NetworkResult<T>()

    data class Error(
        val message: String? = null,
        val code: Int? = null,
        val exception: Exception? = null,
        val apiError: ApiError? = null
    ) : NetworkResult<Nothing>()
}
