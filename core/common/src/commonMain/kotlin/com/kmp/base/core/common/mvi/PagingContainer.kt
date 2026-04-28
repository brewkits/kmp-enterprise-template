package com.kmp.base.core.common.mvi

import kotlinx.serialization.Serializable

/**
 * A reusable container for paginated state in MVI ViewModels.
 *
 * 🚀 BOILERPLATE REDUCTION: Eliminates manual paging state management in features.
 * Prevents race conditions by providing atomic update methods.
 */
@Serializable
data class PagingContainer<T>(
    val items: List<T> = emptyList(),
    val isLoading: Boolean = false,
    val isLastPage: Boolean = false,
    val currentPage: Int = 1,
    val pageSize: Int = 20,
    val error: String? = null
) {
    /**
     * Checks if more items can be loaded.
     * 🛡️ RACE CONDITION PREVENTION: This should be checked before starting a load intent.
     */
    fun canLoadMore(): Boolean = !isLoading && !isLastPage

    /**
     * Returns a copy with isLoading = true.
     */
    fun toLoading(): PagingContainer<T> = copy(isLoading = true, error = null)

    /**
     * Returns a copy with newly loaded items appended.
     */
    fun toSuccess(newItems: List<T>): PagingContainer<T> =
        copy(
            items = items + newItems,
            isLoading = false,
            isLastPage = newItems.size < pageSize,
            currentPage = currentPage + 1,
            error = null
        )

    /**
     * Returns a copy with error state.
     */
    fun toError(message: String?): PagingContainer<T> =
        copy(
            isLoading = false,
            error = message ?: "unknown_error"
        )

    /**
     * Resets the container to initial state.
     */
    fun toReset(): PagingContainer<T> = PagingContainer(pageSize = pageSize)
}
