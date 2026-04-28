package com.kmp.base.core.common.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.kmp.base.core.common.model.PaginatedResponse
import com.kmp.base.core.network.NetworkResult

/**
 * A reusable base PagingSource for fetching data from the API.
 *
 * Handles page calculation and mapping NetworkResult to PagingSource results.
 */
abstract class BasePagingSource<T : Any> : PagingSource<Int, T>() {
    abstract suspend fun fetchData(
        page: Int,
        limit: Int
    ): NetworkResult<PaginatedResponse<T>>

    override fun getRefreshKey(state: PagingState<Int, T>): Int? {
        return state.anchorPosition?.let { anchorPosition ->
            state.closestPageToPosition(anchorPosition)?.prevKey?.plus(1)
                ?: state.closestPageToPosition(anchorPosition)?.nextKey?.minus(1)
        }
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
        val page = params.key ?: 1
        val limit = params.loadSize

        return when (val result = fetchData(page, limit)) {
            is NetworkResult.Success -> {
                val data = result.data ?: return LoadResult.Error(Exception("No data"))
                LoadResult.Page(
                    data = data.items,
                    prevKey = if (page == 1) null else page - 1,
                    nextKey = if (data.items.isEmpty()) null else page + 1
                )
            }
            is NetworkResult.Error -> {
                LoadResult.Error(result.exception ?: Exception(result.message))
            }
        }
    }
}
