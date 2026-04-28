package com.kmp.base.mini_app.booking.impl

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertNotNull

/**
 * Tests for [BookingMiniApp] manifest and lifecycle contract.
 */
class BookingMiniAppTest {

    private fun createApp() = BookingMiniApp()

    @Test
    fun `manifest has correct id`() {
        assertEquals("mini-app-booking", createApp().manifest.id)
    }

    @Test
    fun `manifest has correct name`() {
        assertEquals("Booking Services", createApp().manifest.name)
    }

    @Test
    fun `manifest has correct entryDeepLink`() {
        assertEquals("kmpbase://miniapp/booking", createApp().manifest.entryDeepLink)
    }

    @Test
    fun `manifest version is not blank`() {
        assert(createApp().manifest.version.isNotBlank())
    }

    @Test
    fun `scope is null before launch`() {
        assertNull(createApp().scope)
    }

    @Test
    fun `onCreate does not throw`() {
        val app = createApp()
        app.onCreate() // Should complete without exception
    }

    @Test
    fun `onStart does not throw`() {
        val app = createApp()
        app.onCreate()
        app.onStart()
    }

    @Test
    fun `onStop does not throw`() {
        val app = createApp()
        app.onCreate()
        app.onStart()
        app.onStop()
    }

    @Test
    fun `lifecycle sequence can be repeated`() {
        val app = createApp()
        repeat(3) {
            app.onCreate()
            app.onStart()
            app.onStop()
        }
        // If no exception is thrown, the test passes
    }

    @Test
    fun `manifest required permissions defaults to empty`() {
        assert(createApp().manifest.requiredPermissions.isEmpty())
    }
}
