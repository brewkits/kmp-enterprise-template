package com.kmp.base.core.feature

import com.kmp.base.core.logger.AppLogger

/**
 * [FeatureToggleService] that reads flags from a [RemoteConfigProvider]
 * and falls back to the local [LocalFeatureToggleService] when a remote value is unavailable.
 *
 * Priority chain:
 * ```
 * RemoteFeatureToggleService
 *   └─> RemoteConfigProvider    (Firebase / LaunchDarkly / StaticRemoteConfigProvider)
 *   └─> LocalFeatureToggleService (fallback / local overrides / defaults)
 * ```
 *
 * A/B Testing:
 * Call [trackExposure] at the moment the flagged UI becomes visible (not when isEnabled is called).
 * The [exposureLogger] receives the exposure event for forwarding to your analytics backend.
 */
class RemoteFeatureToggleService(
    private val remote: RemoteConfigProvider,
    private val local: LocalFeatureToggleService = LocalFeatureToggleService(),
    /**
     * Called when [trackExposure] fires. Wire this to Firebase Analytics, Amplitude, etc.
     * Receives the [Feature] and the resolved [FeatureVariant] at the time of exposure.
     */
    private val exposureLogger: ((Feature, FeatureVariant) -> Unit)? = null,
) : FeatureToggleService {
    // Atomic snapshots — replaced wholesale on each refresh, never partially updated.
    private var cachedBool: Map<String, Boolean> = emptyMap()

    private var cachedString: Map<String, String> = emptyMap()

    private var cachedLong: Map<String, Long> = emptyMap()

    // ── FeatureToggleService ──────────────────────────────────────────────────

    override fun isEnabled(feature: Feature): Boolean = cachedBool[feature.key] ?: local.isEnabled(feature)

    override fun getString(feature: Feature): String = cachedString[feature.key] ?: local.getString(feature)

    override fun getLong(feature: Feature): Long = cachedLong[feature.key] ?: local.getLong(feature)

    override fun trackExposure(feature: Feature) {
        val variant = resolveVariant(feature)
        AppLogger.d("FeatureToggle", "Exposure tracked: ${feature.key} = $variant")
        exposureLogger?.invoke(feature, variant)
    }

    override suspend fun refresh(): Boolean {
        val ok = remote.refresh()
        if (ok) {
            val newBool = mutableMapOf<String, Boolean>()
            val newString = mutableMapOf<String, String>()
            val newLong = mutableMapOf<String, Long>()

            Feature.entries.forEach { feature ->
                remote.getBoolean(feature.key)?.let { newBool[feature.key] = it }
                remote.getString(feature.key)?.let { newString[feature.key] = it }
                remote.getLong(feature.key)?.let { newLong[feature.key] = it }
            }

            // Atomic swap — readers never see a partially-updated cache.
            cachedBool = newBool
            cachedString = newString
            cachedLong = newLong
            revisions.value += 1
        }
        return ok
    }

    private val revisions = kotlinx.coroutines.flow.MutableStateFlow(0L)
    override val revision: kotlinx.coroutines.flow.StateFlow<Long> = revisions

    // ── Override support (for QA / DebugFeatureToggleService) ─────────────────

    fun setLocalOverride(
        feature: Feature,
        enabled: Boolean
    ) {
        local.setEnabled(feature, enabled)
    }

    fun setLocalStringOverride(
        feature: Feature,
        value: String
    ) {
        local.setString(feature, value)
    }

    fun setLocalLongOverride(
        feature: Feature,
        value: Long
    ) {
        local.setLong(feature, value)
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun resolveVariant(feature: Feature): FeatureVariant {
        val fromRemote = cachedBool.containsKey(feature.key) ||
            cachedString.containsKey(feature.key) ||
            cachedLong.containsKey(feature.key)

        return FeatureVariant(
            feature = feature,
            boolValue = isEnabled(feature),
            stringValue = getString(feature).takeIf { it.isNotEmpty() },
            longValue = getLong(feature).takeIf { it != 0L },
            source = if (fromRemote) FeatureVariant.Source.REMOTE else FeatureVariant.Source.DEFAULT,
        )
    }
}
