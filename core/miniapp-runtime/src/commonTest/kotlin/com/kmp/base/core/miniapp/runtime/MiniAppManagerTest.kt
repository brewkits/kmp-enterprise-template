package com.kmp.base.core.miniapp.runtime

import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import org.koin.core.scope.Scope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * Tests for [MiniAppManager] lifecycle management.
 * Uses a fake Koin-less registry to avoid scope dependencies.
 */
public class MiniAppManagerTest {
    private val signatureVerifier = object : com.kmp.base.core.miniapp.runtime.security.MiniAppSignatureVerifier {
        override suspend fun verify(manifest: MiniAppManifest) = true
    }

    // ── Fakes ────────────────────────────────────────────────────────────────

    private class FakeMiniApp(
        override val manifest: MiniAppManifest
    ) : MiniApp {
        var createCount = 0
        var startCount = 0
        var stopCount = 0
        override var scope: Scope? = null

        override fun onCreate() {
            createCount++
        }

        override fun onStart() {
            startCount++
        }

        override fun onStop() {
            stopCount++
        }

        @androidx.compose.runtime.Composable
        override fun Content(params: Map<String, String>) {}
    }

    private fun manifest(id: String) =
        MiniAppManifest(
            id = id,
            name = id.replaceFirstChar { it.uppercase() },
            version = "1.0",
            entryDeepLink = "kmpbase://miniapp/$id",
        )

    private fun fakeRegistry(vararg apps: FakeMiniApp): MiniAppRegistry {
        val registry = MiniAppRegistry()
        apps.forEach { registry.register(it) }
        return registry
    }

    // ── Tests ────────────────────────────────────────────────────────────────

    @Test
    public fun `activeApp is null initially`() {
        val registry = fakeRegistry()
        val manager = MiniAppManager(registry, koin = fakeKoin(), signatureVerifier = signatureVerifier)
        assertNull(manager.activeApp.value)
    }

    @Test
    public fun `launchApp with unknown id does nothing`(): Unit =
        runTest {
            val registry = fakeRegistry()
            val manager = MiniAppManager(registry, koin = fakeKoin(), signatureVerifier = signatureVerifier)
            manager.launchApp("nonexistent")
            assertNull(manager.activeApp.value)
        }

    @Test
    public fun `closeCurrentApp when no active app is safe`() {
        val registry = fakeRegistry()
        val manager = MiniAppManager(registry, koin = fakeKoin(), signatureVerifier = signatureVerifier)
        // Should not throw
        manager.closeCurrentApp()
        assertNull(manager.activeApp.value)
    }
}

// Minimal Koin stub to satisfy constructor — scopes not tested here
private fun fakeKoin(): org.koin.core.Koin {
    // We can't easily stub Koin without starting it, so we use the registry
    // without launching an actual app (tests above use unknown id or check initial state).
    // Full lifecycle tests (launchApp success) belong in androidHostTest with Robolectric + Koin.
    return org.koin.dsl
        .koinApplication { }
        .koin
}
