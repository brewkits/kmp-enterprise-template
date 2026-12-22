package com.kmp.base.core.network

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class AuthConfigTest {
    @Test
    internal fun `commonRestPattern recognizes common login paths`() {
        val config = AuthConfig.commonRestPattern()

        assertTrue(config.isPublicPath("/auth/login"))
        assertTrue(config.isPublicPath("/api/auth/login"))
        assertTrue(config.isPublicPath("/v1/auth/login"))
    }

    @Test
    internal fun `commonRestPattern recognizes refresh token paths`() {
        val config = AuthConfig.commonRestPattern()

        assertTrue(config.isPublicPath("/refresh"))
        assertTrue(config.isPublicPath("/token/refresh"))
        assertTrue(config.isPublicPath("/auth/refresh"))
        assertTrue(config.isPublicPath("/api/v1/token/refresh"))
    }

    @Test
    internal fun `commonRestPattern recognizes register paths`() {
        val config = AuthConfig.commonRestPattern()

        assertTrue(config.isPublicPath("/register"))
        assertTrue(config.isPublicPath("/signup"))
        assertTrue(config.isPublicPath("/auth/register"))
    }

    @Test
    internal fun `commonRestPattern recognizes signin variations`() {
        val config = AuthConfig.commonRestPattern()

        assertTrue(config.isPublicPath("/signin"))
        assertTrue(config.isPublicPath("/login"))
    }

    @Test
    internal fun `case insensitive matching works`() {
        val config = AuthConfig.commonRestPattern()

        assertTrue(config.isPublicPath("/AUTH/LOGIN"))
        assertTrue(config.isPublicPath("/Auth/Login"))
        assertTrue(config.isPublicPath("/REFRESH"))
    }

    @Test
    internal fun `rejects private paths`() {
        val config = AuthConfig.commonRestPattern()

        assertFalse(config.isPublicPath("/users"))
        assertFalse(config.isPublicPath("/profile"))
        assertFalse(config.isPublicPath("/api/dashboard"))
        assertFalse(config.isPublicPath("/settings"))
    }

    @Test
    internal fun `custom config with additional paths`() {
        val config = AuthConfig(
            publicPaths = setOf(
                "/health",
                "/ping",
                "/api/v1/public/data"
            )
        )

        assertTrue(config.isPublicPath("/health"))
        assertTrue(config.isPublicPath("/ping"))
        assertTrue(config.isPublicPath("/api/v1/public/data"))

        // Should NOT recognize default paths (custom config)
        assertFalse(config.isPublicPath("/auth/login"))
        assertFalse(config.isPublicPath("/refresh"))
    }

    @Test
    internal fun `custom config extends default paths`() {
        val defaultPaths = setOf(
            "/auth/login",
            "/refresh",
            "/register"
        )

        val customPaths = setOf(
            "/health",
            "/public"
        )

        val config = AuthConfig(
            publicPaths = defaultPaths + customPaths
        )

        // Both default and custom paths recognized
        assertTrue(config.isPublicPath("/auth/login"))
        assertTrue(config.isPublicPath("/refresh"))
        assertTrue(config.isPublicPath("/health"))
        assertTrue(config.isPublicPath("/public"))
    }

    @Test
    internal fun `matches paths with prefixes`() {
        val config = AuthConfig.commonRestPattern()

        // endsWith matching: versioned/prefixed paths ending with a known public suffix
        assertTrue(config.isPublicPath("/api/v1/auth/login"))
        assertTrue(config.isPublicPath("/api/v2/auth/login"))
        assertTrue(config.isPublicPath("/api/v1/token/refresh"))
        assertTrue(config.isPublicPath("/api/v2/auth/register"))

        // Paths that merely CONTAIN a public segment mid-path must NOT be public —
        // contains() matching was a security vulnerability (auth bypass).
        assertFalse(config.isPublicPath("/api/refresh/token")) // "/refresh" is not a suffix
        assertFalse(config.isPublicPath("/v1/token/refresh/new")) // "/refresh" is not a suffix
    }

    @Test
    internal fun `empty config rejects all paths`() {
        val config = AuthConfig.EMPTY

        assertFalse(config.isPublicPath("/auth/login"))
        assertFalse(config.isPublicPath("/refresh"))
        assertFalse(config.isPublicPath("/register"))
        assertFalse(config.isPublicPath("/health"))
    }

    @Test
    internal fun `default constructor creates empty config`() {
        val config = AuthConfig()

        // Default is secure - all paths require auth
        assertFalse(config.isPublicPath("/auth/login"))
        assertFalse(config.isPublicPath("/refresh"))
        assertFalse(config.isPublicPath("/anything"))
    }

    @Test
    internal fun `handles paths with query parameters`() {
        val config = AuthConfig.commonRestPattern()

        // Query string must be stripped before matching
        assertTrue(config.isPublicPath("/auth/login?redirect=/dashboard"))
        assertTrue(config.isPublicPath("/refresh?client_id=123"))
    }

    @Test
    internal fun `handles paths with trailing slashes`() {
        val config = AuthConfig.commonRestPattern()

        // Trailing slash must be stripped before matching
        assertTrue(config.isPublicPath("/auth/login/"))
        assertTrue(config.isPublicPath("/refresh/"))
    }

    @Test
    internal fun `rejects similar but non-matching paths`() {
        val config = AuthConfig.commonRestPattern()

        // "logout" is NOT "login"
        assertFalse(config.isPublicPath("/auth/logout"))

        // "refreshed" ends with "refreshed", not "/refresh" — must NOT be public.
        // (Old contains() implementation wrongly allowed this — security vulnerability.)
        assertFalse(config.isPublicPath("/api/refreshed"))

        // "/user-register" ends with "-register", not "/register" — must NOT be public
        assertFalse(config.isPublicPath("/user-register"))
    }

    @Test
    internal fun `production API paths work correctly`() {
        val config = AuthConfig(
            publicPaths = setOf(
                "/api/v1/auth/login",
                "/api/v1/auth/register",
                "/api/v1/auth/refresh"
            )
        )

        assertTrue(config.isPublicPath("/api/v1/auth/login"))
        assertTrue(config.isPublicPath("/api/v1/auth/register"))
        assertTrue(config.isPublicPath("/api/v1/auth/refresh"))

        assertFalse(config.isPublicPath("/api/v1/users"))
        assertFalse(config.isPublicPath("/api/v1/profile"))
    }

    @Test
    internal fun `a blank or root public path does not make every path public`() {
        val config = AuthConfig(publicPaths = setOf("", "/"))

        assertFalse(config.isPublicPath("/v1/accounts"))
    }
}
