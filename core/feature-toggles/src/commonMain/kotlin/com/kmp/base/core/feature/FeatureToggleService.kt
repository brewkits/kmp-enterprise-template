package com.kmp.base.core.feature

import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.update

interface FeatureToggleService {
    // ── Boolean flags ─────────────────────────────────────────────────────────
    fun isEnabled(feature: Feature): Boolean

    // ── Typed value access (A/B Testing variants) ─────────────────────────────
    fun getString(feature: Feature): String = feature.defaultString ?: ""

    fun getLong(feature: Feature): Long = feature.defaultLong ?: 0L

    /**
     * Records that the user was actually exposed to this feature's variant.
     *
     * Call this at the moment the UI element controlled by the flag becomes visible —
     * NOT when the flag is read. This is critical for A/B test analysis: if the user
     * never sees the variant (e.g. the screen was never opened), it must not count.
     *
     * Default is a no-op so simple boolean-only implementations don't need to override.
     */
    fun trackExposure(feature: Feature) {}

    /** Fetches the latest flag values from the remote source. No-op for local/static implementations. */
    suspend fun refresh(): Boolean = false

    /**
     * Bumped whenever any value may have changed (a refresh, an override). UI that gates on a
     * flag collects it to re-read the flag; the values themselves are read with [isEnabled] etc.
     */
    val revision: kotlinx.coroutines.flow.StateFlow<Long>
        get() = UNCHANGING

    /** Loads persisted debug overrides into memory. No-op except on [OverridableFeatureToggleService]. */
    suspend fun loadOverrides() {}
}

/**
 * All feature flags known to the app.
 *
 * [defaultBool] / [defaultString] / [defaultLong] are the fallback values used when no
 * remote or local override is present. Keep defaults conservative (new features off by default).
 */
private val UNCHANGING: kotlinx.coroutines.flow.StateFlow<Long> = kotlinx.coroutines.flow.MutableStateFlow(0L)

enum class Feature(
    val key: String,
    val defaultBool: Boolean = false,
    val defaultString: String? = null,
    val defaultLong: Long? = null,
) {
    CHAT_MODULE("chat_module", defaultBool = false),
    DARK_MODE("dark_mode", defaultBool = false),
    EXPERIMENTAL_UI("experimental_ui", defaultBool = false),
    PROMO_BANNER_COLOR("variant_promo_color", defaultString = "blue"),
    MAX_RETRY_COUNT("config_max_retry", defaultLong = 3L),
    MIN_APP_VERSION("min_app_version_code", defaultLong = 0L), // Used for Force Update mechanism

    /** Kill switch: off pauses outgoing transfers without a release (incident, maintenance). */
    TRANSFERS_ENABLED("transfers_enabled", defaultBool = true),

    /**
     * Keep a transfer confirmed offline and send it later. Off until the backend promises to
     * remember idempotency keys long enough (doc/backend/WALLET_API.md): without that promise a
     * late retry can charge twice. Turning it off stops new ones; those waiting are still sent.
     */
    OFFLINE_TRANSFERS("offline_transfers", defaultBool = false),
}

/**
 * Tracks the origin of a resolved feature value — useful for debugging and analytics.
 */
data class FeatureVariant(
    val feature: Feature,
    val boolValue: Boolean,
    val stringValue: String?,
    val longValue: Long?,
    val source: Source,
) {
    enum class Source { REMOTE, LOCAL_OVERRIDE, DEFAULT }
}

class LocalFeatureToggleService : FeatureToggleService {
    private val _boolToggles = atomic(emptyMap<Feature, Boolean>())
    private val _stringValues = atomic(emptyMap<Feature, String>())
    private val _longValues = atomic(emptyMap<Feature, Long>())

    override fun isEnabled(feature: Feature): Boolean = _boolToggles.value[feature] ?: feature.defaultBool

    override fun getString(feature: Feature): String = _stringValues.value[feature] ?: feature.defaultString ?: ""

    override fun getLong(feature: Feature): Long = _longValues.value[feature] ?: feature.defaultLong ?: 0L

    fun setEnabled(
        feature: Feature,
        enabled: Boolean
    ) {
        _boolToggles.update { it + (feature to enabled) }
    }

    fun setString(
        feature: Feature,
        value: String
    ) {
        _stringValues.update { it + (feature to value) }
    }

    fun setLong(
        feature: Feature,
        value: Long
    ) {
        _longValues.update { it + (feature to value) }
    }
}
