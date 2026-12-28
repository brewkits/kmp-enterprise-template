package com.kmp.base.core.miniapp.api

import org.koin.core.scope.Scope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests for [MiniAppManifest] and [MiniAppRegistry].
 */
class MiniAppManifestTest {
    @Test
    fun `manifest stores all fields correctly`() {
        val manifest = MiniAppManifest(
            id = "booking",
            name = "Booking App",
            version = "1.0.0",
            iconUrl = "https://cdn.kmpbase.com/icons/booking.png",
            entryDeepLink = "kmpbase://miniapp/booking",
            requiredPermissions = listOf("LOCATION", "CAMERA"),
        )

        assertEquals("booking", manifest.id)
        assertEquals("Booking App", manifest.name)
        assertEquals("1.0.0", manifest.version)
        assertEquals("kmpbase://miniapp/booking", manifest.entryDeepLink)
        assertEquals(2, manifest.requiredPermissions.size)
    }

    @Test
    fun `manifest with optional icon null is valid`() {
        val manifest = MiniAppManifest(
            id = "test",
            name = "Test",
            version = "0.1",
            entryDeepLink = "kmpbase://miniapp/test",
        )

        assertNull(manifest.iconUrl)
        assertTrue(manifest.requiredPermissions.isEmpty())
    }

    @Test
    fun `manifest equality works correctly`() {
        val m1 = MiniAppManifest("a", "A", "1", entryDeepLink = "kmpbase://miniapp/a")
        val m2 = MiniAppManifest("a", "A", "1", entryDeepLink = "kmpbase://miniapp/a")
        assertEquals(m1, m2)
    }
}

class MiniAppRegistryTest {
    private class FakeMiniApp(
        id: String
    ) : MiniApp {
        override val manifest = MiniAppManifest(
            id = id,
            name = id.replaceFirstChar { it.uppercase() },
            version = "1.0",
            entryDeepLink = "kmpbase://miniapp/$id",
        )
        override var scope: Scope? = null

        override fun onCreate() = Unit

        override fun onStart() = Unit

        override fun onStop() = Unit

        @androidx.compose.runtime.Composable
        override fun Content(params: Map<String, String>) = Unit
    }

    @Test
    fun `empty registry has no apps`() {
        val registry = MiniAppRegistry()
        assertTrue(registry.getAllApps().isEmpty())
    }

    @Test
    fun `register and retrieve mini app by id`() {
        val registry = MiniAppRegistry()
        val app = FakeMiniApp("booking")
        registry.register(app)

        val found = registry.getApp("booking")
        assertEquals(app, found)
    }

    @Test
    fun `getApp returns null for unknown id`() {
        val registry = MiniAppRegistry()
        assertNull(registry.getApp("nonexistent"))
    }

    @Test
    fun `register multiple apps`() {
        val registry = MiniAppRegistry()
        registry.registerAll(listOf(FakeMiniApp("a"), FakeMiniApp("b"), FakeMiniApp("c")))
        assertEquals(3, registry.getAllApps().size)
    }

    @Test
    fun `re-registering same id updates the entry`() {
        val registry = MiniAppRegistry()
        val v1 = FakeMiniApp("x")
        val v2 = FakeMiniApp("x")
        registry.register(v1)
        registry.register(v2)
        assertEquals(v2, registry.getApp("x"))
        assertEquals(1, registry.getAllApps().size)
    }
}
