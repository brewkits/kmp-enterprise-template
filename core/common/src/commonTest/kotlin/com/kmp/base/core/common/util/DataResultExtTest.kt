package com.kmp.base.core.common.util

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.error.model.ApiError
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DataResultExtTest {
    @Test
    fun `onSuccess triggers only on Success result`() {
        var called = false
        val success = DataResult.Success("test")
        success.onSuccess {
            called = true
            assertEquals("test", it)
        }
        assertTrue(called)

        called = false
        val error = DataResult.Error(ApiError(code = "500"))
        error.onSuccess { called = true }
        assertTrue(!called)
    }

    @Test
    fun `onError triggers only on Error result`() {
        var called = false
        val error = DataResult.Error(ApiError(code = "500"))
        error.onError {
            called = true
            assertEquals("500", it.code)
        }
        assertTrue(called)

        called = false
        val success = DataResult.Success("test")
        success.onError { called = true }
        assertTrue(!called)
    }

    @Test
    fun `asUiState handles flow transitions`() =
        runTest {
            val results = mutableListOf<String>()
            var loadingCalls = 0

            val flow = flowOf(DataResult.Success("data"))

            flow
                .asUiState(
                    onLoading = { loadingCalls++ },
                    onSuccess = { results.add(it) },
                    onError = { results.add("error") }
                ).collect()

            // 1. onStart calls onLoading(true) -> loadingCalls = 1
            // 2. data arrives, onEach calls onLoading(false) -> loadingCalls = 2
            // 3. onEach calls onSuccess -> results = ["data"]

            assertEquals(listOf("data"), results)
            assertEquals(2, loadingCalls)
        }
}
