package com.kmp.base.core.common.util

import com.kmp.base.core.common.mvi.GlobalMviEvents
import com.kmp.base.core.common.mvi.GlobalMviEvent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import app.cash.turbine.test
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionManagerTest {
    @Test
    fun `isLoggedIn uses reader and caches result`() {
        var readCount = 0
        val manager = SessionManagerImpl(
            readIsLoggedIn = {
                readCount++
                true
            },
            onClearData = {}
        )

        // First call triggers read
        assertTrue(manager.isLoggedIn)
        assertEquals(1, readCount)

        // Second call uses cache
        assertTrue(manager.isLoggedIn)
        assertEquals(1, readCount)
    }

    @Test
    fun `onLoginSuccess updates cache immediately`() {
        var readCount = 0
        val manager = SessionManagerImpl(
            readIsLoggedIn = {
                readCount++
                false
            },
            onClearData = {}
        )

        assertFalse(manager.isLoggedIn)
        manager.onLoginSuccess("user-42")
        assertTrue(manager.isLoggedIn)
        assertEquals("user-42", manager.userId)
        assertEquals(1, readCount) // Should not have re-read from storage
    }

    @Test
    fun `logout clears data and emits event`() =
        runTest {
            var dataCleared = false
            val manager = SessionManagerImpl(
                readIsLoggedIn = { true },
                onClearData = { dataCleared = true }
            )

            GlobalMviEvents.events.test {
                manager.logout()
                assertTrue(dataCleared)
                assertFalse(manager.isLoggedIn)
                assertEquals(GlobalMviEvent.Logout, awaitItem())
            }
        }

    @Test
    fun `logout is idempotent and prevents race conditions`() =
        runTest {
            var clearCount = 0
            val manager = SessionManagerImpl(
                readIsLoggedIn = { true },
                onClearData = {
                    clearCount++
                    // simulate some work
                    kotlinx.coroutines.delay(10)
                }
            )

            // Launch multiple logout calls simultaneously
            val jobs = List<Job>(5) {
                launch {
                    manager.logout()
                }
            }
            jobs.joinAll()

            // Data should only be cleared ONCE
            assertEquals(1, clearCount)
            assertFalse(manager.isLoggedIn)
        }
}
