package com.kmp.base.core.common.model

import kotlinx.serialization.Serializable

/**
 * Generic paginated response wrapper for API lists.
 */
@Serializable
data class PaginatedResponse<T>(
    val items: List<T> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val perPage: Int = 20,
    val totalPages: Int = 1,
    val meta: Map<String, String>? = null
)
