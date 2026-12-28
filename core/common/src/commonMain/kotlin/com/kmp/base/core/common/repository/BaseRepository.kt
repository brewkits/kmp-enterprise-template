package com.kmp.base.core.common.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity
import kotlinx.coroutines.Dispatchers
import kotlin.time.Clock
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.firstOrNull

abstract class BaseRepository(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    protected fun <T> requestApi(apiCall: suspend () -> NetworkResult<T>): Flow<DataResult<T>> =
        flow {
            when (val result = apiCall()) {
                is NetworkResult.Success -> {
                    val data = result.data
                    if (data != null) {
                        emit(DataResult.Success(data))
                    } else {
                        // FIX: Unit as T causes ClassCastException when T is not Unit.
                        // Server returning null data (e.g. 204 No Content) is valid — emit
                        // a null-safe success instead of an unsafe cast.
                        @Suppress("UNCHECKED_CAST")
                        emit(DataResult.Success(null as T))
                    }
                }

                is NetworkResult.Error -> {
                    val error = result.apiError ?: ApiError(
                        code = result.code?.toString(),
                        messageKey = result.message ?: "error_unknown",
                        severity = ErrorSeverity.MEDIUM,
                        action = ErrorAction.NONE
                    )
                    emit(DataResult.Error(error))
                }
            }
        }.flowOn(ioDispatcher)

    protected fun <RESULT, ENTITY> networkBoundResource(
        query: () -> Flow<RESULT>,
        fetch: suspend () -> NetworkResult<ENTITY>,
        saveFetchResult: suspend (ENTITY) -> Unit,
        shouldFetch: (RESULT?) -> Boolean = { true }
    ): Flow<DataResult<RESULT>> =
        flow {
            emit(DataResult.Loading)

            val localData = query().firstOrNull()
            // Cached data is shown first, so a failed refresh still leaves something on screen.
            if (localData != null) emit(DataResult.Success(localData))
            if (!shouldFetch(localData)) return@flow

            val result = fetch()
            when (result) {
                is NetworkResult.Success -> {
                    val fetchedData = result.data
                    if (fetchedData != null) {
                        saveFetchResult(fetchedData)
                    }
                    query().collect { emit(DataResult.Success(it)) }
                }

                is NetworkResult.Error -> {
                    emit(DataResult.Error(result.apiError ?: ApiError(messageKey = "network_error")))
                }
            }
        }.flowOn(ioDispatcher)

    /**
     * Cache-TTL-aware variant of [networkBoundResource] with optional delta-sync support.
     *
     * Behavior:
     * 1. Serve cached data immediately (stale-while-revalidate pattern).
     * 2. If cache is expired (or its key is not found), fetch from network in background.
     * 3. On successful fetch, write to DB and update cache timestamp.
     *
     * Delta sync: when [sinceTimestampMs] is non-null, it is passed as the `since` argument
     * to [fetch]. The API layer can use it as a `?since=<ms>` query parameter to return only
     * records modified after the given timestamp, reducing payload size for incremental syncs.
     *
     * [cache] says how long data is fresh and where its age is kept (delegates to
     *   [CacheMetadataDao] wired via [DatabaseManager]).
     * [sinceTimestampMs] — if provided, passed to [fetch] for server-side incremental filtering.
     */
    protected fun <RESULT, ENTITY> networkBoundResourceWithTtl(
        cache: CachePolicy,
        sinceTimestampMs: Long? = null,
        query: () -> Flow<RESULT>,
        fetch: suspend (sinceMs: Long?) -> NetworkResult<ENTITY>,
        saveFetchResult: suspend (ENTITY) -> Unit,
    ): Flow<DataResult<RESULT>> =
        flow {
            emit(DataResult.Loading)

            val localData = query().firstOrNull()

            // Serve cache immediately if available
            if (localData != null) {
                emit(DataResult.Success(localData))
            }

            // Check TTL — skip network if cache is still fresh
            val cachedAt = cache.savedAt(cache.key)
            val isFresh = cachedAt != null &&
                (Clock.System.now().toEpochMilliseconds() - cachedAt) < cache.ttlMs
            if (isFresh && localData != null) return@flow

            // Cache expired or missing — fetch from network (pass sinceMs for delta sync)
            val result = fetch(sinceTimestampMs)
            when (result) {
                is NetworkResult.Success -> {
                    val fetchedData = result.data
                    if (fetchedData != null) {
                        saveFetchResult(fetchedData)
                        cache.markSaved(cache.key, Clock.System.now().toEpochMilliseconds(), cache.ttlMs)
                    }
                    query().collect { emit(DataResult.Success(it)) }
                }

                is NetworkResult.Error -> {
                    // If we already emitted cached data, don't replace it with an error
                    if (localData == null) {
                        emit(DataResult.Error(result.apiError ?: ApiError(messageKey = "network_error")))
                    }
                }
            }
        }.flowOn(ioDispatcher)
}

/** How long one resource stays fresh, and the store that remembers when it was saved. */
class CachePolicy(
    /** Unique per resource, e.g. `"markets_list"` or `"user_${id}"`. */
    val key: String,
    val ttlMs: Long = DEFAULT_TTL_MS,
    val savedAt: suspend (key: String) -> Long?,
    val markSaved: suspend (key: String, atMs: Long, ttlMs: Long) -> Unit,
) {
    companion object {
        const val DEFAULT_TTL_MS: Long = 300_000L
    }
}
