package com.kmp.base.core.navigation

import com.kmp.base.core.logger.AppLogger

/**
 * Enhanced DeepLinkRouter with input sanitization and exhaustive routing.
 */
object DeepLinkRouter {
    private const val SCHEME = "kmpbase"
    private val UNIVERSAL_HOSTS = setOf("kmpbase.com", "www.kmpbase.com")

    /** Prefix used to encode a Mini-App target inside [NavRoute.Home.tab]. See [toNavRoute]. */
    const val MINI_APP_TAB_PREFIX = "miniapp:"

    fun parse(uri: String): DeepLinkRoute? {
        // Support both kmpbase:// custom scheme and https:// Universal/App Links
        val normalizedUri = when {
            uri.startsWith("https://") || uri.startsWith("http://") -> convertUniversalLink(uri) ?: return null
            uri.startsWith("$SCHEME://") -> uri
            else -> return null
        }

        // 🚀 SECURITY HARDENING: Prevent URI injection or XSS-like payloads
        val cleanedUri = normalizedUri.trim()
        if (cleanedUri.length > 512) return null // Excessive length check

        val lowerUri = cleanedUri.lowercase()
        if (lowerUri.contains("<script>") || lowerUri.contains("javascript:") || lowerUri.contains("data:")) {
            com.kmp.base.core.logger.AppLogger
                // Not the URI itself: query strings can carry tokens and would end up in logs.
                .w("DEEP_LINK", "Blocked potentially malicious deep link (${uri.length} chars)")
            return null
        }

        val uriWithoutScheme = cleanedUri.removePrefix("$SCHEME://")
        // Strip fragment (#section) before splitting on query params so that
        // "kmpbase://market#section?foo=bar" still resolves to "market".
        val withoutFragment = uriWithoutScheme.substringBefore("#")
        val parts = withoutFragment.split("?")
        val hostAndPath = parts[0].trim('/').lowercase()
        val queryParams = if (parts.size > 1) parseQuery(parts[1]) else emptyMap()

        return when {
            hostAndPath == "market" -> {
                DeepLinkRoute.Market
            }

            hostAndPath == "portfolio" -> {
                DeepLinkRoute.Portfolio
            }

            hostAndPath == "settings" -> {
                DeepLinkRoute.Settings
            }

            hostAndPath == "login" -> {
                DeepLinkRoute.Login
            }

            hostAndPath == "home" -> {
                DeepLinkRoute.Home
            }

            hostAndPath == "profile" -> {
                DeepLinkRoute.UserProfile
            }

            hostAndPath == "debug/features" -> {
                DeepLinkRoute.DebugFeatures
            }

            hostAndPath.startsWith("miniapp/") -> {
                val appId = hostAndPath.removePrefix("miniapp/").substringBefore("/")
                DeepLinkRoute.MiniApp(appId, queryParams)
            }

            else -> {
                DeepLinkRoute.Unknown
            }
        }
    }

    /**
     * Maps a parsed deep link to a shell [NavRoute] for the app host to execute.
     *
     * @param allowDebugRoutes pass `true` only in debug builds. Deep links, push payloads and SDUI
     *   actions all come from outside the app, so in release they must not open debug screens.
     */
    fun toNavRoute(
        route: DeepLinkRoute,
        allowDebugRoutes: Boolean = false
    ): NavRoute? =
        when (route) {
            DeepLinkRoute.Market -> NavRoute.Home("market")

            DeepLinkRoute.Portfolio -> NavRoute.Home("portfolio")

            DeepLinkRoute.Settings -> NavRoute.Home("settings")

            // Signed out, the login screen is already showing; signed in, a link must not leave the session.
            DeepLinkRoute.Login -> null

            DeepLinkRoute.Home -> NavRoute.Home(null)

            DeepLinkRoute.UserProfile -> NavRoute.Home("profile")

            DeepLinkRoute.DebugFeatures -> if (allowDebugRoutes) NavRoute.DebugFeatures else null

            // Mini-apps are hosted on Home as a layer; encode the target appId in `tab`
            // so the host can launch it. Query params aren't carried through yet —
            // MiniAppManager.launchApp(id) has no params parameter to receive them.
            is DeepLinkRoute.MiniApp -> NavRoute.Home(tab = "$MINI_APP_TAB_PREFIX${route.appId}")

            DeepLinkRoute.Unknown -> null

            is DeepLinkRoute.Web -> null
        }

    private fun parseQuery(query: String): Map<String, String> =
        query
            .split("&")
            .mapNotNull { param ->
                val kv = param.split("=", limit = 2)
                if (kv.size == 2) decodeUrlComponent(kv[0]) to decodeUrlComponent(kv[1]) else null
            }.toMap()

    /** Minimal application/x-www-form-urlencoded decoder: '+' → space, %XX → byte. */
    private fun decodeUrlComponent(value: String): String {
        val bytes = mutableListOf<Byte>()
        var i = 0
        while (i < value.length) {
            when (val c = value[i]) {
                '+' -> {
                    bytes.add(' '.code.toByte())
                    i++
                }

                '%' -> {
                    val hex = value.getOrNull(i + 1)?.toString().orEmpty() + value.getOrNull(i + 2)?.toString().orEmpty()
                    val byte = hex.toIntOrNull(16)
                    if (byte != null && hex.length == 2) {
                        bytes.add(byte.toByte())
                        i += 3
                    } else {
                        bytes.add(c.code.toByte())
                        i++
                    }
                }

                else -> {
                    bytes.add(c.code.toByte())
                    i++
                }
            }
        }
        return bytes.toByteArray().decodeToString()
    }

    /**
     * Converts an https:// Universal Link / App Link into a kmpbase:// URI so
     * the existing parse() logic can handle it uniformly.
     *
     * Example: https://kmpbase.com/market?symbol=BTC → kmpbase://market?symbol=BTC
     */
    private fun convertUniversalLink(httpsUri: String): String? {
        val withoutScheme = httpsUri.substringAfter("://")
        val host = withoutScheme.substringBefore("/")
        if (host !in UNIVERSAL_HOSTS) return null
        val path = withoutScheme.substringAfter("/", missingDelimiterValue = "")
        return "$SCHEME://$path"
    }
}
