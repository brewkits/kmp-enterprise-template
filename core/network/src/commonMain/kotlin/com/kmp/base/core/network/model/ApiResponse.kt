package com.kmp.base.core.network.model

import kotlinx.serialization.Serializable
import com.kmp.base.core.error.model.ApiError

@Serializable
data class ApiResponse<T>(
    val data: T? = null,
    val error: ApiError? = null
) {
    companion object
}
