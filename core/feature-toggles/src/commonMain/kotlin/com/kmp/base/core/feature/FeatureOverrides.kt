package com.kmp.base.core.feature

import com.kmp.base.core.storage.SecureStorage

/**
 * Feature values a developer forced on this device, kept across restarts under
 * `ft_bool_<feature.key>`, `ft_str_<feature.key>` and `ft_long_<feature.key>`.
 */
class FeatureOverrides internal constructor(
    private val delegate: FeatureToggleService,
    private val storage: SecureStorage,
    /** When false nothing is loaded and nothing can be set: see [OverridableFeatureToggleService]. */
    private val enabled: Boolean,
) {
    internal var bools: Map<String, Boolean> = emptyMap()
        private set

    internal var strings: Map<String, String> = emptyMap()
        private set

    internal var longs: Map<String, Long> = emptyMap()
        private set

    /** Load all persisted debug overrides into memory. Call once at app startup. */
    suspend fun load() {
        if (!enabled) return
        val newBool = mutableMapOf<String, Boolean>()
        val newString = mutableMapOf<String, String>()
        val newLong = mutableMapOf<String, Long>()

        Feature.entries.forEach { feature ->
            storage.getBoolean(boolKey(feature))?.let { newBool[feature.key] = it }
            storage.getString(stringKey(feature))?.let { newString[feature.key] = it }
            storage.getLong(longKey(feature))?.let { newLong[feature.key] = it }
        }

        bools = newBool
        strings = newString
        longs = newLong
    }

    fun hasOverride(feature: Feature): Boolean =
        bools.containsKey(feature.key) ||
            strings.containsKey(feature.key) ||
            longs.containsKey(feature.key)

    /** Returns the active override variant for [feature], or null if none is set. */
    fun getOverrideVariant(feature: Feature): FeatureVariant? {
        if (!hasOverride(feature)) return null
        return FeatureVariant(
            feature = feature,
            boolValue = bools[feature.key] ?: delegate.isEnabled(feature),
            stringValue = strings[feature.key] ?: delegate.getString(feature).takeIf { it.isNotEmpty() },
            longValue = longs[feature.key] ?: delegate.getLong(feature).takeIf { it != 0L },
            source = FeatureVariant.Source.LOCAL_OVERRIDE,
        )
    }

    suspend fun setBoolOverride(
        feature: Feature,
        value: Boolean
    ) {
        if (!enabled) return
        storage.saveBoolean(boolKey(feature), value)
        bools = bools + (feature.key to value)
    }

    suspend fun setStringOverride(
        feature: Feature,
        value: String
    ) {
        if (!enabled) return
        storage.saveString(stringKey(feature), value)
        strings = strings + (feature.key to value)
    }

    suspend fun setLongOverride(
        feature: Feature,
        value: Long
    ) {
        if (!enabled) return
        storage.saveLong(longKey(feature), value)
        longs = longs + (feature.key to value)
    }

    suspend fun clearOverride(feature: Feature) {
        storage.remove(boolKey(feature))
        storage.remove(stringKey(feature))
        storage.remove(longKey(feature))
        bools = bools - feature.key
        strings = strings - feature.key
        longs = longs - feature.key
    }

    suspend fun clearAllOverrides() {
        Feature.entries.forEach { f ->
            storage.remove(boolKey(f))
            storage.remove(stringKey(f))
            storage.remove(longKey(f))
        }
        bools = emptyMap()
        strings = emptyMap()
        longs = emptyMap()
    }
}

private fun boolKey(f: Feature) = "ft_bool_${f.key}"

private fun stringKey(f: Feature) = "ft_str_${f.key}"

private fun longKey(f: Feature) = "ft_long_${f.key}"
