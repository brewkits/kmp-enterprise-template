package com.kmp.base.core.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class DeepLinkRouterTest {
    // ── Valid routes ──────────────────────────────────────────────────────────

    @Test
    fun `market deep link resolves to Market route`() {
        assertEquals(DeepLinkRoute.Market, DeepLinkRouter.parse("kmpbase://market"))
    }

    @Test
    fun `portfolio deep link resolves to Portfolio route`() {
        assertEquals(DeepLinkRoute.Portfolio, DeepLinkRouter.parse("kmpbase://portfolio"))
    }

    @Test
    fun `settings deep link resolves to Settings route`() {
        assertEquals(DeepLinkRoute.Settings, DeepLinkRouter.parse("kmpbase://settings"))
    }

    @Test
    fun `login deep link resolves to Login route`() {
        assertEquals(DeepLinkRoute.Login, DeepLinkRouter.parse("kmpbase://login"))
    }

    @Test
    fun `home deep link resolves to Home route`() {
        assertEquals(DeepLinkRoute.Home, DeepLinkRouter.parse("kmpbase://home"))
    }

    @Test
    fun `profile deep link resolves to UserProfile route`() {
        assertEquals(DeepLinkRoute.UserProfile, DeepLinkRouter.parse("kmpbase://profile"))
    }

    @Test
    fun `debug features deep link resolves to DebugFeatures route`() {
        assertEquals(DeepLinkRoute.DebugFeatures, DeepLinkRouter.parse("kmpbase://debug/features"))
    }

    // ── Unknown route ─────────────────────────────────────────────────────────

    @Test
    fun `unknown path resolves to Unknown route`() {
        assertEquals(DeepLinkRoute.Unknown, DeepLinkRouter.parse("kmpbase://nonexistent"))
    }

    // ── Scheme validation ─────────────────────────────────────────────────────

    @Test
    fun `wrong scheme returns null`() {
        assertNull(DeepLinkRouter.parse("https://market"))
        assertNull(DeepLinkRouter.parse("http://kmpbase/market"))
        assertNull(DeepLinkRouter.parse("ftp://market"))
    }

    @Test
    fun `empty string returns null`() {
        assertNull(DeepLinkRouter.parse(""))
    }

    // ── Security hardening ────────────────────────────────────────────────────

    @Test
    fun `URI longer than 512 chars returns null`() {
        val longUri = "kmpbase://" + "a".repeat(503)
        assertNull(DeepLinkRouter.parse(longUri))
    }

    @Test
    fun `URI with script tag injection is blocked`() {
        assertNull(DeepLinkRouter.parse("kmpbase://market<script>alert(1)</script>"))
    }

    @Test
    fun `URI with javascript injection is blocked`() {
        assertNull(DeepLinkRouter.parse("kmpbase://javascript:alert(1)"))
    }

    @Test
    fun `URI with data scheme injection is blocked`() {
        assertNull(DeepLinkRouter.parse("kmpbase://data:text/html,<h1>XSS</h1>"))
    }

    // ── Case insensitivity ────────────────────────────────────────────────────

    @Test
    fun `path matching is case insensitive`() {
        assertEquals(DeepLinkRoute.Market, DeepLinkRouter.parse("kmpbase://MARKET"))
        assertEquals(DeepLinkRoute.Login, DeepLinkRouter.parse("kmpbase://LOGIN"))
    }

    // ── Query params and fragments ────────────────────────────────────────────

    @Test
    fun `query params are stripped before path matching`() {
        assertEquals(DeepLinkRoute.Market, DeepLinkRouter.parse("kmpbase://market?tab=crypto"))
        assertEquals(DeepLinkRoute.Portfolio, DeepLinkRouter.parse("kmpbase://portfolio?sort=asc"))
    }

    @Test
    fun `fragment is stripped before path matching`() {
        assertEquals(DeepLinkRoute.Market, DeepLinkRouter.parse("kmpbase://market#section"))
    }

    @Test
    fun `fragment before query param is stripped correctly`() {
        assertEquals(DeepLinkRoute.Market, DeepLinkRouter.parse("kmpbase://market#section?foo=bar"))
    }

    // ── toNavRoute() mapping ──────────────────────────────────────────────────

    @Test
    fun `toNavRoute maps Market to Home nav route`() {
        assertEquals(NavRoute.Home("market"), DeepLinkRouter.toNavRoute(DeepLinkRoute.Market))
    }

    @Test
    fun `toNavRoute maps Portfolio to Home nav route`() {
        assertEquals(NavRoute.Home("portfolio"), DeepLinkRouter.toNavRoute(DeepLinkRoute.Portfolio))
    }

    @Test
    fun `toNavRoute maps Login to Login nav route`() {
        assertEquals(NavRoute.Login, DeepLinkRouter.toNavRoute(DeepLinkRoute.Login))
    }

    @Test
    fun `toNavRoute maps DebugFeatures to DebugFeatures nav route in debug builds`() {
        assertEquals(
            NavRoute.DebugFeatures,
            DeepLinkRouter.toNavRoute(DeepLinkRoute.DebugFeatures, allowDebugRoutes = true)
        )
    }

    @Test
    fun `debug screen is unreachable from outside the app by default`() {
        // Deep links, push payloads and SDUI actions all come from outside the app.
        assertNull(DeepLinkRouter.toNavRoute(DeepLinkRoute.DebugFeatures))
        assertNull(
            DeepLinkRouter.toNavRoute(DeepLinkRouter.parse("kmpbase://debug/features")!!, allowDebugRoutes = false)
        )
    }

    @Test
    fun `toNavRoute returns null for Unknown`() {
        assertNull(DeepLinkRouter.toNavRoute(DeepLinkRoute.Unknown))
    }

    @Test
    fun `toNavRoute returns null for Web`() {
        assertNull(DeepLinkRouter.toNavRoute(DeepLinkRoute.Web("https://example.com")))
    }

    // ── parse + toNavRoute round-trip ─────────────────────────────────────────

    @Test
    fun `login deep link round-trip resolves to Login NavRoute`() {
        val parsed = DeepLinkRouter.parse("kmpbase://login")
        assertIs<DeepLinkRoute.Login>(parsed)
        assertEquals(NavRoute.Login, DeepLinkRouter.toNavRoute(parsed))
    }

    @Test
    fun `debug features deep link round-trip resolves to DebugFeatures NavRoute in debug builds`() {
        val parsed = DeepLinkRouter.parse("kmpbase://debug/features")
        assertIs<DeepLinkRoute.DebugFeatures>(parsed)
        assertEquals(NavRoute.DebugFeatures, DeepLinkRouter.toNavRoute(parsed, allowDebugRoutes = true))
    }

    // ── Universal Links (https://) ────────────────────────────────────────────

    @Test
    fun `https universal link market resolves to Market`() {
        assertEquals(DeepLinkRoute.Market, DeepLinkRouter.parse("https://kmpbase.com/market"))
    }

    @Test
    fun `https www universal link portfolio resolves correctly`() {
        assertEquals(DeepLinkRoute.Portfolio, DeepLinkRouter.parse("https://www.kmpbase.com/portfolio"))
    }

    @Test
    fun `https universal link with query params resolves correctly`() {
        assertEquals(DeepLinkRoute.Market, DeepLinkRouter.parse("https://kmpbase.com/market?symbol=BTC"))
    }

    @Test
    fun `https from unknown host returns null`() {
        assertNull(DeepLinkRouter.parse("https://evil.com/market"))
    }

    @Test
    fun `https universal link settings resolves correctly`() {
        assertEquals(DeepLinkRoute.Settings, DeepLinkRouter.parse("https://kmpbase.com/settings"))
    }

    @Test
    fun `https universal link login resolves correctly`() {
        assertEquals(DeepLinkRoute.Login, DeepLinkRouter.parse("https://kmpbase.com/login"))
    }
}
