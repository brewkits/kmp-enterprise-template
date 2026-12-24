package com.kmp.base.feature.wallet.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.common.mvi.PagingContainer
import com.kmp.base.core.common.mvi.UiAction
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.feature.wallet.data.Transaction
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource

@Immutable
data class ActivityState(
    val page: PagingContainer<Transaction> = PagingContainer(pageSize = ActivityViewModel.PAGE_SIZE),
    /** The server's cursor for the next page; null before the first page and after the last. */
    val cursor: String? = null,
)

sealed interface ActivitySideEffect

/** The whole history, a page at a time, newest first. */
class ActivityViewModel(
    private val remote: WalletRemoteDataSource,
) : BaseMviViewModel<ActivityState, ActivitySideEffect>(initialState = ActivityState()) {
    init {
        loadMore()
    }

    fun loadMore() =
        execute {
            if (!state.page.canLoadMore()) return@execute
            val cursor = state.cursor
            reduce { copy(page = page.toLoading()) }
            launchEffect(onFailure = { reduce { copy(page = page.toError(it.message)) } }) {
                val result = remote.transactions(cursor = cursor, limit = PAGE_SIZE)
                execute {
                    when (result) {
                        is NetworkResult.Success -> {
                            val received = result.data
                            reduce {
                                val loaded = page.toSuccess(received?.items.orEmpty())
                                copy(
                                    page = loaded.copy(isLastPage = received?.nextCursor == null),
                                    cursor = received?.nextCursor,
                                )
                            }
                        }

                        is NetworkResult.Error -> {
                            reduce { copy(page = page.toError(result.message)) }
                        }
                    }
                }
            }
        }

    fun retry() = loadMore()

    fun back() = onAction(UiAction.NavigateBack)

    companion object {
        const val PAGE_SIZE = 20
    }
}
