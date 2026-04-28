package com.kmp.base.core.feature

/**
 * Platform-agnostic contract for reading remote configuration values.
 *
 * Implement this interface to plug in any remote config backend:
 * - Firebase Remote Config
 * - LaunchDarkly
 * - AWS AppConfig
 * - In-house feature flag service
 *
 * Usage in DI:
 * ```kotlin
 * single<RemoteConfigProvider> {
 *     StaticRemoteConfigProvider(
 *         overrides = mapOf("chat_module" to "true")
 *     )
 * }
 * // Or, once Firebase is configured:
 * // single<RemoteConfigProvider> { FirebaseRemoteConfigProvider(get()) }
 * ```
 */
interface RemoteConfigProvider {
    /**
     * Fetch the latest remote config values from the backend.
     * @return `true` if the fetch succeeded; `false` on failure (falls back to cached values).
     */
    suspend fun refresh(): Boolean

    /** Read a boolean flag. Returns `null` if the key doesn't exist remotely. */
    suspend fun getBoolean(key: String): Boolean?

    /** Read a string value. Returns `null` if the key doesn't exist remotely. */
    suspend fun getString(key: String): String?

    /** Read a long value. Returns `null` if the key doesn't exist remotely. */
    suspend fun getLong(key: String): Long?
}

/**
 * Static in-memory implementation — useful for:
 * - Unit tests
 * - DEMO / DEV builds
 * - Gradual rollout before connecting a real remote config backend
 *
 * Pass an overrides map at construction time, or call [setOverride] dynamically.
 */
class StaticRemoteConfigProvider(
    private val overrides: Map<String, Any> = emptyMap()
) : RemoteConfigProvider {
    private val _overrides = overrides.toMutableMap()

    override suspend fun refresh(): Boolean = true // Nothing to fetch

    override suspend fun getBoolean(key: String): Boolean? = _overrides[key] as? Boolean

    override suspend fun getString(key: String): String? = _overrides[key] as? String

    override suspend fun getLong(key: String): Long? = _overrides[key] as? Long

    /** Override a flag at runtime (useful in integration tests). */
    fun setOverride(
        key: String,
        value: Any
    ) {
        _overrides[key] = value
    }
}
