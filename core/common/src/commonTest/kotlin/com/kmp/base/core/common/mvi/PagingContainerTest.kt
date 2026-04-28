package com.kmp.base.core.common.mvi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PagingContainerTest {
    @Test
    fun `initial state is correct`() {
        val container = PagingContainer<String>()
        assertTrue(container.items.isEmpty())
        assertFalse(container.isLoading)
        assertFalse(container.isLastPage)
        assertEquals(1, container.currentPage)
        assertEquals(20, container.pageSize)
    }

    @Test
    fun `toLoading sets isLoading to true`() {
        val container = PagingContainer<String>(error = "previous error")
        val loading = container.toLoading()
        assertTrue(loading.isLoading)
        assertEquals(null, loading.error)
    }

    @Test
    fun `toSuccess appends items and updates page`() {
        val container = PagingContainer<String>(pageSize = 2)
        val items = listOf("1", "2")
        val success = container.toSuccess(items)

        assertEquals(2, success.items.size)
        assertEquals(listOf("1", "2"), success.items)
        assertFalse(success.isLoading)
        assertFalse(success.isLastPage) // 2 < 2 is false
        assertEquals(2, success.currentPage)
    }

    @Test
    fun `toSuccess detects if last page`() {
        val container = PagingContainer<String>(pageSize = 5)
        val items = listOf("1", "2")
        val success = container.toSuccess(items)

        assertTrue(success.isLastPage) // 2 < 5
    }

    @Test
    fun `toError sets error and stops loading`() {
        val container = PagingContainer<String>(isLoading = true)
        val error = container.toError("something went wrong")

        assertFalse(error.isLoading)
        assertEquals("something went wrong", error.error)
    }

    @Test
    fun `toError handles null message`() {
        val container = PagingContainer<String>(isLoading = true)
        val error = container.toError(null)

        assertEquals("unknown_error", error.error)
    }

    @Test
    fun `toReset returns initial state`() {
        val container = PagingContainer<String>(
            items = listOf("1"),
            currentPage = 5,
            pageSize = 10
        )
        val reset = container.toReset()

        assertTrue(reset.items.isEmpty())
        assertEquals(1, reset.currentPage)
        assertEquals(10, reset.pageSize) // preserves pageSize
    }

    @Test
    fun `canLoadMore returns true only when not loading and not last page`() {
        assertTrue(PagingContainer<String>().canLoadMore())
        assertFalse(PagingContainer<String>(isLoading = true).canLoadMore())
        assertFalse(PagingContainer<String>(isLastPage = true).canLoadMore())
    }
}
