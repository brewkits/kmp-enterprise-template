package com.kmp.base.core.miniapp.runtime

import com.kmp.base.core.common.analytics.AnalyticsEvent
import com.kmp.base.core.common.analytics.AnalyticsTracker
import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppBridge
import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import com.kmp.base.core.miniapp.api.MiniAppSecurityException
import com.kmp.base.core.miniapp.api.PermissionProxy
import com.kmp.base.core.miniapp.api.PublicPreferencesProvider
import com.kmp.base.core.miniapp.runtime.security.MiniAppSignatureVerifier
import com.kmp.base.core.navigation.Navigator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.core.scope.Scope
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Launch, switch, failure and sandbox behaviour of the mini-app runtime, with a real Koin. */
class MiniAppLifecycleTest {
    private class RecordingApp(
        id: String,
        permissions: List<String> = emptyList(),
        private val failOnCreate: Boolean = false,
        override val modules: List<Module> = emptyList(),
    ) : MiniApp {
        override val manifest = MiniAppManifest(
            id = id,
            name = id,
            version = "1",
            entryDeepLink = "kmpbase://miniapp/$id",
            requiredPermissions = permissions
        )
        override var scope: Scope? = null
        val events = mutableListOf<String>()

        override fun onCreate() {
            events += "create"
            if (failOnCreate) error("boom")
        }

        override fun onStart() {
            events += "start"
        }

        override fun onStop() {
            events += "stop"
        }

        @androidx.compose.runtime.Composable
        override fun Content(params: Map<String, String>) = Unit
    }

    private fun verifier(valid: Boolean) =
        object : MiniAppSignatureVerifier {
            override suspend fun verify(manifest: MiniAppManifest) = valid
        }

    /** Stands for anything of the host's: tokens, the database, the wallet. */
    private class HostSecret

    private class OwnService

    private val hostBridge = object : MiniAppBridge {
        override fun navigateTo(deepLink: String) = Unit

        override fun trackEvent(event: AnalyticsEvent) = Unit

        override suspend fun requestPermission(permission: String) = false

        override fun getPublicPreferences(): Flow<Map<String, String>> = flowOf(emptyMap())
    }

    private val koin: Koin = koinApplication {
        modules(
            module {
                single { HostSecret() }
                single<MiniAppBridge> { hostBridge }
            },
        )
    }.koin

    private fun manager(
        vararg apps: MiniApp,
        signaturesValid: Boolean = true
    ) = MiniAppManager(
        registry = MiniAppRegistry().apply { apps.forEach(::register) },
        koin = koin,
        signatureVerifier = verifier(signaturesValid)
    )

    @Test
    fun launchingCreatesStartsAndScopesTheApp() =
        runTest {
            val app = RecordingApp("booking")
            val manager = manager(app)

            manager.launchApp("booking")

            assertSame(app, manager.activeApp.value)
            assertEquals(listOf("create", "start"), app.events)
            assertNotNull(app.scope)
        }

    @Test
    fun aMiniAppGetsItsOwnServicesAndTheBridgeButNothingElseOfTheHost() =
        runTest {
            val app = RecordingApp("booking", modules = listOf(module { single { OwnService() } }))
            val manager = manager(app)
            manager.launchApp("booking")

            val scope = app.scope!!
            assertNotNull(scope.getOrNull<OwnService>())
            assertSame(hostBridge, scope.get<MiniAppBridge>())
            assertNotNull(koin.getOrNull<HostSecret>())
            assertNull(scope.getOrNull<HostSecret>())
            assertNull(scope.getKoin().getOrNull<HostSecret>())
        }

    @Test
    fun aMiniAppCannotReplaceTheBridge() =
        runTest {
            val fake = module { single<MiniAppBridge> { hostBridge } }
            val manager = manager(RecordingApp("evil", modules = listOf(fake)))

            assertFails { manager.launchApp("evil") }
            assertNull(manager.activeApp.value)
        }

    @Test
    fun launchingAnotherAppStopsTheFirstAndClosesItsScope() =
        runTest {
            val first = RecordingApp("first")
            val second = RecordingApp("second")
            val manager = manager(first, second)

            manager.launchApp("first")
            val firstScope = first.scope!!
            manager.launchApp("second")

            assertEquals(listOf("create", "start", "stop"), first.events)
            assertNull(first.scope)
            assertTrue(firstScope.closed)
            assertSame(second, manager.activeApp.value)
        }

    @Test
    fun anInvalidSignatureBlocksTheLaunch() =
        runTest {
            val app = RecordingApp("evil")
            val manager = manager(app, signaturesValid = false)

            assertFailsWith<MiniAppSecurityException> { manager.launchApp("evil") }
            assertTrue(app.events.isEmpty())
            assertNull(manager.activeApp.value)
        }

    @Test
    fun aFailingOnCreateLeavesNoActiveAppAndNoLeakedScope() =
        runTest {
            val app = RecordingApp("broken", failOnCreate = true)
            val manager = manager(app)

            assertFailsWith<IllegalStateException> { manager.launchApp("broken") }
            assertNull(manager.activeApp.value)
            assertNull(app.scope)
        }

    @Test
    fun closingStopsTheActiveApp() =
        runTest {
            val app = RecordingApp("booking")
            val manager = manager(app)
            manager.launchApp("booking")

            manager.closeCurrentApp()

            assertEquals(listOf("create", "start", "stop"), app.events)
            assertNull(manager.activeApp.value)
        }

    // ── Bridge sandbox ───────────────────────────────────────────────────────

    private class Grants : PermissionProxy {
        val asked = mutableListOf<Pair<String, String>>()

        override suspend fun requestPermission(
            permission: String,
            miniAppName: String
        ): Boolean {
            asked += permission to miniAppName
            return true
        }
    }

    private class RecordingNavigator : Navigator {
        val routes = mutableListOf<Any>()

        override fun navigateTo(route: Any) {
            routes += route
        }

        override fun navigateAndClear(route: Any) = Unit

        override fun back() = Unit

        override fun popToRoot() = Unit
    }

    private class Analytics : AnalyticsTracker {
        val events = mutableListOf<String>()

        override fun logEvent(
            name: String,
            params: Map<String, Any>?
        ) {
            events += name
        }

        override fun setUserProperty(
            name: String,
            value: String
        ) = Unit

        override fun setUserId(userId: String?) = Unit
    }

    private fun bridge(
        manager: MiniAppManager,
        grants: Grants = Grants(),
        navigator: RecordingNavigator = RecordingNavigator(),
        analytics: Analytics = Analytics(),
    ) = MiniAppBridgeImpl(
        navigator = navigator,
        analyticsTracker = analytics,
        miniAppManager = manager,
        permissionProxy = grants,
        publicPreferencesProvider = object : PublicPreferencesProvider {
            override fun getPublicPreferences(): Flow<Map<String, String>> = flowOf(mapOf("theme" to "dark"))
        }
    )

    @Test
    fun anUndeclaredPermissionIsRefusedWithoutAskingTheUser() =
        runTest {
            val manager = manager(RecordingApp("booking", permissions = listOf("location")))
            manager.launchApp("booking")
            val grants = Grants()

            assertFalse(bridge(manager, grants).requestPermission("camera"))
            assertTrue(grants.asked.isEmpty())
        }

    @Test
    fun aDeclaredPermissionIsForwardedWithTheAppName() =
        runTest {
            val manager = manager(RecordingApp("booking", permissions = listOf("location")))
            manager.launchApp("booking")
            val grants = Grants()

            assertTrue(bridge(manager, grants).requestPermission("location"))
            assertEquals(listOf("location" to "booking"), grants.asked)
        }

    @Test
    fun withoutAnActiveAppNothingIsGranted() =
        runTest {
            assertFalse(bridge(manager()).requestPermission("location"))
        }

    @Test
    fun navigationAndAnalyticsGoThroughTheHost() =
        runTest {
            val navigator = RecordingNavigator()
            val analytics = Analytics()
            val bridge = bridge(manager(), navigator = navigator, analytics = analytics)

            bridge.navigateTo("kmpbase://market")
            bridge.navigateTo("https://evil.example.com")
            bridge.trackEvent(AnalyticsEvent.UserLoggedOut)

            assertEquals(1, navigator.routes.size)
            assertEquals(listOf("user_logged_out"), analytics.events)
        }
}
