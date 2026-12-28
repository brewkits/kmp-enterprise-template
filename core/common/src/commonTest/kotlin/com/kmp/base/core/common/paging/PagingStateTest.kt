package com.kmp.base.core.common.paging

import com.kmp.base.core.error.model.ApiError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PagingStateTest {
    private val error = ApiError(messageKey = "offline")

    @Test
    fun `empty and first load are told apart`() {
        assertTrue(PagingState<Int>().isEmpty)
        assertFalse(PagingState<Int>().isFirstLoad)
        assertTrue(PagingState<Int>(isLoadingMore = true).isFirstLoad)
        assertFalse(PagingState<Int>(isLoadingMore = true).isEmpty)
    }

    @Test
    fun `a page is appended and clears the previous error`() {
        val state = PagingState(items = listOf(1), isLoadingMore = true, error = error)
            .appendPage(listOf(2), nextCursor = "c", hasMore = false)

        assertEquals(PagingState(items = listOf(1, 2), hasMore = false, nextCursor = "c"), state)
    }

    @Test
    fun `an error keeps the items already loaded`() {
        val state = PagingState(items = listOf(1), isLoadingMore = true).withError(error)

        assertEquals(listOf(1), state.items)
        assertFalse(state.isLoadingMore)
        assertEquals(error, state.error)
    }

    @Test
    fun `reset starts over`() {
        val state = PagingState(items = listOf(1), nextCursor = "c", error = error).reset(listOf(9))

        assertEquals(listOf(9), state.items)
        assertNull(state.nextCursor)
        assertNull(state.error)
    }
}
