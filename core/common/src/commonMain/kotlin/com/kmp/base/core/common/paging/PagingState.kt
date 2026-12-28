package com.kmp.base.core.common.paging

import com.kmp.base.core.error.model.ApiError

/**
 * Reusable MVI state mixin for paginated lists.
 *
 * Mix this into your feature state to get consistent pagination behaviour
 * across all list screens (chat history, user feeds, search results, etc.).
 *
 * Usage in a feature state:
 * ```kotlin
 * data class ConversationListState(
 *     val isLoading: Boolean = false,
 *     val conversations: PagingState<Conversation> = PagingState()
 * )
 * ```
 *
 * Usage in a ViewModel:
 * ```kotlin
 * execute {
 *     reduce { copy(conversations = conversations.copy(isLoadingMore = true)) }
 *     val page = conversationRepository.getPage(state.conversations.nextCursor)
 *     reduce {
 *         copy(conversations = conversations.appendPage(page.items, page.nextCursor, page.hasMore))
 *     }
 * }
 * ```
 */
data class PagingState<T>(
    /** All items loaded so far (accumulated across pages). */
    val items: List<T> = emptyList(),
    /** True while a page fetch is in progress. */
    val isLoadingMore: Boolean = false,
    /** False when the server indicates no more pages are available. */
    val hasMore: Boolean = true,
    /** Cursor / offset for the next page fetch. `null` = first page. */
    val nextCursor: String? = null,
    /** Non-null if the last page fetch failed. */
    val error: ApiError? = null
) {
    /** True if the very first page has never been loaded. */
    val isEmpty: Boolean get() = items.isEmpty() && !isLoadingMore

    /** True if we're loading the very first page (no items yet). */
    val isFirstLoad: Boolean get() = items.isEmpty() && isLoadingMore

    /** Append a new page of items to the existing list. */
    fun appendPage(
        newItems: List<T>,
        nextCursor: String?,
        hasMore: Boolean
    ): PagingState<T> =
        copy(
            items = items + newItems,
            isLoadingMore = false,
            hasMore = hasMore,
            nextCursor = nextCursor,
            error = null
        )

    /** Replace all items (e.g. after a pull-to-refresh). */
    fun reset(
        firstPageItems: List<T> = emptyList(),
        nextCursor: String? = null,
        hasMore: Boolean = true
    ): PagingState<T> =
        PagingState(
            items = firstPageItems,
            isLoadingMore = false,
            hasMore = hasMore,
            nextCursor = nextCursor,
            error = null
        )

    /** Mark a load error without discarding already-loaded items. */
    fun withError(error: ApiError): PagingState<T> =
        copy(
            isLoadingMore = false,
            error = error
        )
}
