package com.kmp.base.core.common.repository

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.network.NetworkResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock

class BaseRepositoryTest {
    private class Repository : BaseRepository(UnconfinedTestDispatcher()) {
        val cache = MutableStateFlow<String?>(null)
        var fetches = 0
        var cachedAt: Long? = null

        fun request(result: NetworkResult<String>) = requestApi { result }

        fun bound(
            result: NetworkResult<String>,
            shouldFetch: Boolean = true
        ) = networkBoundResource(
            query = { cache },
            fetch = {
                fetches++
                result
            },
            saveFetchResult = { cache.value = it },
            shouldFetch = { shouldFetch }
        )

        fun withTtl(result: NetworkResult<String>) =
            networkBoundResourceWithTtl(
                cache = CachePolicy(
                    key = "k",
                    ttlMs = 60_000,
                    savedAt = { cachedAt },
                    markSaved = { _, at, _ -> cachedAt = at },
                ),
                query = { cache },
                fetch = {
                    fetches++
                    result
                },
                saveFetchResult = { cache.value = it },
            )
    }

    private val offlineError = ApiError(messageKey = "offline")
    private val offline = NetworkResult.Error(code = null, exception = null, apiError = offlineError)

    @Test
    fun `a request maps success and keeps the server error`() =
        runTest {
            val repository = Repository()

            assertEquals(DataResult.Success("v"), repository.request(NetworkResult.Success("v")).first())
            assertEquals(DataResult.Error(ApiError(messageKey = "offline")), repository.request(offline).first())
        }

    @Test
    fun `a failure without a server error still carries its code`() =
        runTest {
            val error = Repository()
                .request(NetworkResult.Error(code = 500, exception = null, message = null, apiError = null))
                .first()

            assertIs<DataResult.Error>(error)
            assertEquals("500", error.apiError.code)
            assertEquals("error_unknown", error.apiError.messageKey)
        }

    @Test
    fun `fetched data is saved and then read back from the cache`() =
        runTest {
            val repository = Repository()

            val results = repository.bound(NetworkResult.Success("fresh")).take(2).toList()

            assertEquals(listOf(DataResult.Loading, DataResult.Success("fresh")), results)
            assertEquals("fresh", repository.cache.value)
        }

    @Test
    fun `no request is made when the cache is good enough`() =
        runTest {
            val repository = Repository().apply { cache.value = "cached" }

            val results = repository.bound(offline, shouldFetch = false).toList()

            assertEquals(listOf(DataResult.Loading, DataResult.Success("cached")), results)
            assertEquals(0, repository.fetches)
        }

    @Test
    fun `a failed fetch is reported`() =
        runTest {
            val results = Repository().bound(offline).toList()

            assertIs<DataResult.Error>(results.last())
        }

    @Test
    fun `a fresh cache entry is served without a request`() =
        runTest {
            val repository = Repository().apply {
                cache.value = "cached"
                cachedAt = Clock.System.now().toEpochMilliseconds()
            }

            val results = repository.withTtl(offline).toList()

            assertEquals(listOf(DataResult.Loading, DataResult.Success("cached")), results)
            assertEquals(0, repository.fetches)
        }

    @Test
    fun `a stale entry survives a failed refresh without an error`() =
        runTest {
            val repository = Repository().apply {
                cache.value = "stale"
                cachedAt = 0
            }

            val results = repository.withTtl(offline).toList()

            assertEquals(listOf(DataResult.Loading, DataResult.Success("stale")), results)
            assertEquals(1, repository.fetches)
        }

    @Test
    fun `an empty cache reports the failure`() =
        runTest {
            assertIs<DataResult.Error>(Repository().withTtl(offline).toList().last())
        }

    @Test
    fun `a successful refresh records when it happened`() =
        runTest {
            val repository = Repository()

            repository.withTtl(NetworkResult.Success("new")).take(2).toList()

            assertEquals("new", repository.cache.value)
            assertEquals(true, repository.cachedAt != null)
        }
}
