package com.kmp.base.feature.showcase.data

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import com.kmp.base.core.network.showcase.ShowcaseTools

/**
 * A mini-app whose manifest claims a signature nobody made: what a repackaged or tampered
 * bundle looks like to the host. Listed in the demo's mini-app store so that opening it runs
 * the real MiniAppSignatureVerifier and is refused; its content can never be shown.
 */
internal class TamperedMiniApp : MiniApp {
    override val manifest = MiniAppManifest(
        id = "coupons",
        name = "Lucky Coupons",
        version = "9.9.9",
        entryDeepLink = "kmpbase://miniapp/coupons",
        requiredPermissions = listOf("android.permission.READ_CONTACTS"),
        signature = "c2lnbmVkLWJ5LXNvbWVvbmUtZWxzZQ==",
    )

    override var scope: org.koin.core.scope.Scope? = null

    override fun onCreate() = Unit

    override fun onStart() = Unit

    override fun onStop() = Unit

    @Composable
    override fun Content(params: Map<String, String>) = Text("This should never be visible.")

    companion object {
        /** Registers it in demo builds (those with fault injection) only. */
        fun registerFor(
            tools: ShowcaseTools,
            registry: MiniAppRegistry,
        ): Boolean {
            if (tools.chaos == null) return false
            registry.register(TamperedMiniApp())
            return true
        }
    }
}
