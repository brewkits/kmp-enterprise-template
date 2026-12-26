package com.kmp.base.core.feature

import com.kmp.base.core.storage.SecureStorage

/**
 * [FeatureToggleService] that layers debug overrides on top of a delegate (typically
 * [RemoteFeatureToggleService]).
 *
 * Priority chain:
 * ```
 * OverridableFeatureToggleService
 *   └─> in-memory override map   (persisted to [SecureStorage], survives app restarts)
 *   └─> delegate                 (RemoteFeatureToggleService → RemoteConfigProvider → LocalDefaults)
 * ```
 *
 * Usage:
 * 1. Inject this class as [FeatureToggleService] via Koin.
 * 2. Call [loadOverrides] early in app startup (e.g. inside AppViewModel.init).
 * 3. The DebugFeatureDashboard calls [setBoolOverride] / [clearOverride] / [clearAllOverrides].
 *
 * Storage key schema:  `ft_bool_<feature.key>`, `ft_str_<feature.key>`, `ft_long_<feature.key>`
 */
class OverridableFeatureToggleService(
    private val delegate: FeatureToggleService,
    private val storage: SecureStorage,
    /**
     * Whether stored overrides are honoured. Debug builds only: in a release build an override
     * (MIN_APP_VERSION = 0, a kill switch turned back on) would let local state defeat remote
     * config, and nothing legitimate writes overrides there.
     */
    private val overridesEnabled: Boolean = true,
) : FeatureToggleService {
    private var boolOverrides: Map<String, Boolean> = emptyMap()

    private var stringOverrides: Map<String, String> = emptyMap()

    private var longOverrides: Map<String, Long> = emptyMap()

    // ── FeatureToggleService ──────────────────────────────────────────────────

    override fun isEnabled(feature: Feature): Boolean = boolOverrides[feature.key] ?: delegate.isEnabled(feature)

    override fun getString(feature: Feature): String = stringOverrides[feature.key] ?: delegate.getString(feature)

    override fun getLong(feature: Feature): Long = longOverrides[feature.key] ?: delegate.getLong(feature)

    override fun trackExposure(feature: Feature) = delegate.trackExposure(feature)

    override suspend fun refresh(): Boolean = delegate.refresh()

    // Remote changes come from the delegate; local overrides apply on the next app start
    // (loadOverrides), which recomposes everything anyway.
    override val revision: kotlinx.coroutines.flow.StateFlow<Long> get() = delegate.revision

    // ── Startup ───────────────────────────────────────────────────────────────

    /** Load all persisted debug overrides into memory. Call once at app startup. */
    override suspend fun loadOverrides() {
        if (!overridesEnabled) return
        val newBool = mutableMapOf<String, Boolean>()
        val newString = mutableMapOf<String, String>()
        val newLong = mutableMapOf<String, Long>()

        Feature.entries.forEach { feature ->
            storage.getBoolean(boolKey(feature))?.let { newBool[feature.key] = it }
            storage.getString(stringKey(feature))?.let { newString[feature.key] = it }
            storage.getLong(longKey(feature))?.let { newLong[feature.key] = it }
        }

        boolOverrides = newBool
        stringOverrides = newString
        longOverrides = newLong
    }

    // ── Debug override API ────────────────────────────────────────────────────

    fun hasOverride(feature: Feature): Boolean =
        boolOverrides.containsKey(feature.key) ||
            stringOverrides.containsKey(feature.key) ||
            longOverrides.containsKey(feature.key)

    /** Returns the active override variant for [feature], or null if none is set. */
    fun getOverrideVariant(feature: Feature): FeatureVariant? {
        if (!hasOverride(feature)) return null
        return FeatureVariant(
            feature = feature,
            boolValue = boolOverrides[feature.key] ?: delegate.isEnabled(feature),
            stringValue = stringOverrides[feature.key] ?: delegate.getString(feature).takeIf { it.isNotEmpty() },
            longValue = longOverrides[feature.key] ?: delegate.getLong(feature).takeIf { it != 0L },
            source = FeatureVariant.Source.LOCAL_OVERRIDE,
        )
    }

    suspend fun setBoolOverride(
        feature: Feature,
        value: Boolean
    ) {
        if (!overridesEnabled) return
        storage.saveBoolean(boolKey(feature), value)
        boolOverrides = boolOverrides + (feature.key to value)
    }

    suspend fun setStringOverride(
        feature: Feature,
        value: String
    ) {
        if (!overridesEnabled) return
        storage.saveString(stringKey(feature), value)
        stringOverrides = stringOverrides + (feature.key to value)
    }

    suspend fun setLongOverride(
        feature: Feature,
        value: Long
    ) {
        if (!overridesEnabled) return
        storage.saveLong(longKey(feature), value)
        longOverrides = longOverrides + (feature.key to value)
    }

    suspend fun clearOverride(feature: Feature) {
        storage.remove(boolKey(feature))
        storage.remove(stringKey(feature))
        storage.remove(longKey(feature))
        boolOverrides = boolOverrides - feature.key
        stringOverrides = stringOverrides - feature.key
        longOverrides = longOverrides - feature.key
    }

    suspend fun clearAllOverrides() {
        Feature.entries.forEach { f ->
            storage.remove(boolKey(f))
            storage.remove(stringKey(f))
            storage.remove(longKey(f))
        }
        boolOverrides = emptyMap()
        stringOverrides = emptyMap()
        longOverrides = emptyMap()
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun boolKey(f: Feature) = "ft_bool_${f.key}"

    private fun stringKey(f: Feature) = "ft_str_${f.key}"

    private fun longKey(f: Feature) = "ft_long_${f.key}"
}
