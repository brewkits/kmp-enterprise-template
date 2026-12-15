package com.kmp.base.mini_app.booking.impl

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests for [BookingMiniApp] manifest and lifecycle contract.
 */
public class BookingMiniAppTest {
    private fun createApp() = BookingMiniApp()

    @Test
    public fun manifest_has_correct_id() {
        assertEquals("booking", createApp().manifest.id)
        // Deep links resolve a mini-app by id.
        assertEquals("kmpbase://miniapp/${createApp().manifest.id}", createApp().manifest.entryDeepLink)
    }

    @Test
    public fun manifest_has_correct_name() {
        assertEquals("Booking Services", createApp().manifest.name)
    }

    @Test
    public fun manifest_has_correct_entryDeepLink() {
        assertEquals("kmpbase://miniapp/booking", createApp().manifest.entryDeepLink)
    }

    @Test
    public fun manifest_version_is_not_blank() {
        assertTrue(createApp().manifest.version.isNotBlank())
    }

    @Test
    public fun scope_is_null_before_launch() {
        assertNull(createApp().scope)
    }

    @Test
    public fun onCreate_does_not_throw() {
        val app = createApp()
        app.onCreate() // Should complete without exception
    }

    @Test
    public fun onStart_does_not_throw() {
        val app = createApp()
        app.onCreate()
        app.onStart()
    }

    @Test
    public fun onStop_does_not_throw() {
        val app = createApp()
        app.onCreate()
        app.onStart()
        app.onStop()
    }

    @Test
    public fun lifecycle_sequence_can_be_repeated() {
        val app = createApp()
        repeat(3) {
            app.onCreate()
            app.onStart()
            app.onStop()
        }
        // If no exception is thrown, the test passes
    }

    @Test
    public fun manifest_required_permissions_contains_expected_permissions() {
        assertTrue(createApp().manifest.requiredPermissions.contains("android.permission.ACCESS_FINE_LOCATION"))
    }
}
