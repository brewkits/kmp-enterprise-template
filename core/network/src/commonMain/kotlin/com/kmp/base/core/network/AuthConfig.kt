package com.kmp.base.core.network

/**
 * Configuration for authentication behavior in NetworkClient.
 *
 * Defines which endpoints should bypass authentication (public endpoints).
 * This prevents NetworkClient from sending Authorization header to public endpoints.
 *
 * ## Design Philosophy
 *
 * This is a **pure configuration class** with NO assumptions about API structure.
 * The app layer must EXPLICITLY define which endpoints are public.
 *
 * ## Usage
 *
 * ```kotlin
 * // Define your API's public endpoints explicitly
 * val authConfig = AuthConfig(
 *     publicPaths = setOf(
 *         "/api/v1/auth/login",
 *         "/api/v1/auth/register",
 *         "/api/v1/token/refresh",
 *         "/api/v1/health"
 *     )
 * )
 *
 * val client = NetworkClient(
 *     tokenStorage = storage,
 *     environment = env,
 *     authConfig = authConfig
 * )
 * ```
 *
 * ## Common Pattern Examples (For Reference Only)
 *
 * **REST API Pattern:**
 * ```kotlin
 * AuthConfig(publicPaths = setOf("/auth/login", "/auth/register", "/auth/refresh"))
 * ```
 *
 * **Versioned API Pattern:**
 * ```kotlin
 * AuthConfig(publicPaths = setOf("/v2/authenticate", "/v2/signup", "/v2/renew"))
 * ```
 *
 * **OAuth2 Pattern:**
 * ```kotlin
 * AuthConfig(publicPaths = setOf("/oauth/token", "/oauth/authorize"))
 * ```
 *
 * **GraphQL Pattern (single endpoint, no public paths):**
 * ```kotlin
 * AuthConfig(publicPaths = emptySet())  // Auth handled via headers
 * ```
 *
 * @param publicPaths Set of path patterns that don't require authentication.
 *                    Paths are matched using endsWith() and contains() for flexibility.
 *                    **Must be explicitly provided by app layer.**
 */
data class AuthConfig(
    val publicPaths: Set<String> = emptySet() // Default: NO public paths (secure by default)
) {
    companion object {
        /**
         * Empty configuration with no public paths.
         *
         * This is the **secure default** - all endpoints require authentication.
         * Use this for APIs where auth is handled differently (e.g., GraphQL with auth headers).
         *
         * Example:
         * ```kotlin
         * val client = NetworkClient(
         *     authConfig = AuthConfig.EMPTY
         * )
         * // All requests will include Authorization header
         * ```
         */
        val EMPTY = AuthConfig(publicPaths = emptySet())

        /**
         * Helper function to create config for common REST API patterns.
         *
         * **WARNING:** This is just a convenience helper, NOT a default.
         * Only use if your API exactly matches this pattern.
         *
         * Includes:
         * - `/auth/login`, `/login`, `/signin`
         * - `/auth/register`, `/register`, `/signup`
         * - `/auth/refresh`, `/token/refresh`, `/refresh`
         *
         * If your API uses different paths, create your own config explicitly.
         *
         * Example:
         * ```kotlin
         * // Only use if your API matches these exact patterns
         * val authConfig = AuthConfig.commonRestPattern()
         *
         * // Better: Define your actual API paths
         * val authConfig = AuthConfig(
         *     publicPaths = setOf("/api/v2/authenticate", "/api/v2/signup")
         * )
         * ```
         */
        fun commonRestPattern(): AuthConfig =
            AuthConfig(
                publicPaths = setOf(
                    // Login variants
                    "/auth/login",
                    "/login",
                    "/signin",
                    // Registration variants
                    "/auth/register",
                    "/register",
                    "/signup",
                    // Token refresh variants
                    "/auth/refresh",
                    "/token/refresh",
                    "/refresh"
                )
            )
    }

    /**
     * Checks if a given path should bypass authentication.
     *
     * Normalizes the incoming path (strips query string and trailing slash) before
     * matching, then uses endsWith() only — NOT contains() — to prevent substring
     * false-positives.
     *
     * Example attack: publicPath "/login" must NOT match "/admin/user-login-history".
     * Example legit:  publicPath "/auth/login" matches "/api/v1/auth/login" (suffix).
     *
     * @param path The request path to check (may include query string or trailing slash)
     * @return true if normalized path ends with any configured public path suffix
     */
    fun isPublicPath(path: String): Boolean {
        // Normalize: strip query string (?...) and trailing slash so that
        // "/auth/login/" and "/auth/login?redirect=/" both match "/auth/login".
        val normalizedPath = path.substringBefore("?").trimEnd('/')

        // FIX: replaced contains() with endsWith() to prevent substring auth-bypass.
        // e.g. publicPath "/refresh" must NOT match "/api/refresh/token".
        return publicPaths.any { publicPath ->
            val suffix = publicPath.trimEnd('/')
            // "" or "/" would be a suffix of every path and make the whole API public.
            suffix.isNotEmpty() && normalizedPath.endsWith(suffix, ignoreCase = true)
        }
    }
}
