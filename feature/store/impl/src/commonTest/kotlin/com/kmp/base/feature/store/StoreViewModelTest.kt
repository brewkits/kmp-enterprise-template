package com.kmp.base.feature.store

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModel
import androidx.compose.runtime.Composable
import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import com.kmp.base.core.miniapp.runtime.MiniAppManager
import com.kmp.base.core.miniapp.runtime.security.MiniAppSignatureVerifierImpl
import com.kmp.base.core.network.AppFlavor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.koin.dsl.koinApplication
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class StoreViewModelTest {
    private class App(
        id: String,
        signature: String,
        private val failOnCreate: Boolean = false,
    ) : MiniApp {
        override val manifest = MiniAppManifest(
            id = id,
            name = id.uppercase(),
            version = "1.0.0",
            entryDeepLink = "kmpbase://miniapp/$id",
            signature = signature,
        )
        override var scope: org.koin.core.scope.Scope? = null
        var started = false

        var creations = 0

        override fun onCreate() {
            creations++
            check(!failOnCreate) { "broken bundle" }
        }

        override fun onStart() {
            started = true
        }

        override fun onStop() = Unit

        @Composable
        override fun Content(params: Map<String, String>) = Unit
    }

    private val signed = App("signed", "valid_sig_signed")
    private val forged = App("forged", "c2lnbmVkLWJ5LXNvbWVvbmUtZWxzZQ==")
    private val broken = App("broken", "valid_sig_broken", failOnCreate = true)
    private val registry = MiniAppRegistry().apply { registerAll(listOf(signed, forged, broken)) }

    // The production verifier as a debug demo build configures it: demo signatures pass, a
    // forged one still has to verify against a publisher key, and there is none.
    private val verifier = MiniAppSignatureVerifierImpl(flavor = AppFlavor.DEMO, allowDemoBypass = true)
    private val koin = koinApplication { }.koin
    private val manager = MiniAppManager(registry, koin, verifier)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    private fun viewModel() = StoreViewModel(registry, verifier, manager).also { opened += it }

    private val opened = mutableListOf<ViewModel>()

    // Their work runs on real threads. Left running, it would reach Dispatchers.Main after the
    // reset and fail whichever test happens to come next.
    @AfterTest
    fun tearDown() {
        runTest {
            opened.forEach {
                it.viewModelScope.coroutineContext.job
                    .cancelAndJoin()
            }
        }
        Dispatchers.resetMain()
    }

    @Test
    fun eachAppCarriesTheVerifiersVerdict() =
        runTest {
            val state = viewModel().state.first { !it.loading }

            val verdicts = state.entries.associate { it.manifest.id to it.verified }
            assertEquals(mapOf("broken" to true, "forged" to false, "signed" to true), verdicts)
        }

    @Test
    fun aSignedAppOpensThroughTheManager() =
        runTest {
            val vm = viewModel()
            vm.state.first { !it.loading }

            vm.open("signed")
            val done = vm.state.first { it.opening == null && manager.activeApp.value != null }

            assertEquals(signed, manager.activeApp.value)
            assertEquals(true, signed.started)
            assertNull(done.refused)
        }

    @Test
    fun aForgedAppIsRefusedAndNeverStarts() =
        runTest {
            val vm = viewModel()
            vm.state.first { !it.loading }

            vm.open("forged")
            val done = vm.state.first { it.refused != null }

            assertEquals("forged", done.refused)
            assertNull(manager.activeApp.value)
            assertEquals(false, forged.started)
        }

    @Test
    fun anAppThatCrashesOnLaunchDoesNotLockTheStore() =
        runTest {
            val vm = viewModel()
            vm.state.first { !it.loading }

            vm.open("broken")
            // A tap while the broken app is still opening is ignored, as it should be; one of the
            // later taps must get through, or the store is locked.
            withContext(Dispatchers.Default) {
                withTimeout(10.seconds) {
                    while (manager.activeApp.value == null) {
                        vm.open("signed")
                        delay(20)
                    }
                }
            }
            assertEquals(1, broken.creations)
            assertEquals(signed, manager.activeApp.value)
        }
}
