package com.kmp.base.core.navigation

/**
 * Typed deep link routes for the app.
 *
 * URI scheme: `kmpbase://`
 */
sealed class DeepLinkRoute {
    data object Home : DeepLinkRoute()

    data object Wallet : DeepLinkRoute()

    data object Apps : DeepLinkRoute()

    data object Market : DeepLinkRoute()

    data object Portfolio : DeepLinkRoute()

    data object Login : DeepLinkRoute()

    data object UserProfile : DeepLinkRoute()

    data object Settings : DeepLinkRoute()

    data class Web(
        val url: String
    ) : DeepLinkRoute()

    data object DebugFeatures : DeepLinkRoute()

    data class MiniApp(
        val appId: String,
        val params: Map<String, String> = emptyMap()
    ) : DeepLinkRoute()

    data object Unknown : DeepLinkRoute()
}
