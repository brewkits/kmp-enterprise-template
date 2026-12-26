package com.kmp.base.feature.store

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import com.kmp.base.core.miniapp.runtime.MiniAppManager
import com.kmp.base.core.miniapp.runtime.security.MiniAppSignatureVerifierImpl
import com.kmp.base.core.network.AppFlavor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StoreScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private class App(
        id: String,
        name: String,
        signature: String,
        permissions: List<String> = emptyList(),
    ) : MiniApp {
        override val manifest = MiniAppManifest(
            id = id,
            name = name,
            version = "2.0.0",
            entryDeepLink = "kmpbase://miniapp/$id",
            requiredPermissions = permissions,
            signature = signature,
        )
        override var scope: org.koin.core.scope.Scope? = null

        override fun onCreate() = Unit

        override fun onStart() = Unit

        override fun onStop() = Unit

        @Composable
        override fun Content(params: Map<String, String>) = Unit
    }

    private val registry = MiniAppRegistry().apply {
        register(App("tickets", "Tickets", "valid_sig_tickets", listOf("android.permission.CAMERA")))
        register(App("coupons", "Lucky Coupons", "Zm9yZ2Vk"))
    }
    private val verifier = MiniAppSignatureVerifierImpl(flavor = AppFlavor.DEMO, allowDemoBypass = true)
    private val manager = MiniAppManager(
        registry,
        koinApplication { modules(module { scope(named("MiniAppScope")) { } }) }.koin,
        verifier,
    )

    private fun waitFor(text: String) =
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }

    @Test
    fun listsAppsWithTheirSignatureAndPermissions() {
        val viewModel = StoreViewModel(registry, verifier, manager)
        compose.setContent { StoreScreen(viewModel) }

        waitFor("Tickets")
        waitFor("Signature verified")
        waitFor("Signature does not verify")
        waitFor("Asks for: your camera")
        waitFor("Needs no permissions")
    }

    @Test
    fun openingTheForgedAppShowsItWasBlocked() {
        val viewModel = StoreViewModel(registry, verifier, manager)
        compose.setContent { StoreScreen(viewModel) }
        waitFor("Lucky Coupons")

        compose.onNodeWithTag("open_coupons").performClick()

        waitFor("Blocked")
        assertEquals(null, manager.activeApp.value)
    }

    @Test
    fun openingASignedAppHandsItToTheManager() {
        val viewModel = StoreViewModel(registry, verifier, manager)
        compose.setContent { StoreScreen(viewModel) }
        waitFor("Tickets")

        compose.onNodeWithTag("open_tickets").performClick()

        compose.waitUntil(timeoutMillis = 10_000) { manager.activeApp.value != null }
        assertEquals(
            "tickets",
            manager.activeApp.value
                ?.manifest
                ?.id
        )
    }
}
