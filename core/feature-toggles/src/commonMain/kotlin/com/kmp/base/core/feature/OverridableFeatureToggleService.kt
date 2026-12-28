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
 * 3. The DebugFeatureDashboard edits [overrides].
 */
class OverridableFeatureToggleService(
    private val delegate: FeatureToggleService,
    storage: SecureStorage,
    /**
     * Whether stored overrides are honoured. Debug builds only: in a release build an override
     * (MIN_APP_VERSION = 0, a kill switch turned back on) would let local state defeat remote
     * config, and nothing legitimate writes overrides there.
     */
    private val overridesEnabled: Boolean = true,
) : FeatureToggleService {
    /** What a developer has overridden on this device. */
    val overrides = FeatureOverrides(delegate, storage, overridesEnabled)

    override fun isEnabled(feature: Feature): Boolean = overrides.bools[feature.key] ?: delegate.isEnabled(feature)

    override fun getString(feature: Feature): String = overrides.strings[feature.key] ?: delegate.getString(feature)

    override fun getLong(feature: Feature): Long = overrides.longs[feature.key] ?: delegate.getLong(feature)

    override fun trackExposure(feature: Feature) = delegate.trackExposure(feature)

    override suspend fun refresh(): Boolean = delegate.refresh()

    // Remote changes come from the delegate; local overrides apply on the next app start
    // (loadOverrides), which recomposes everything anyway.
    override val revision: kotlinx.coroutines.flow.StateFlow<Long> get() = delegate.revision

    override suspend fun loadOverrides() = overrides.load()
}
