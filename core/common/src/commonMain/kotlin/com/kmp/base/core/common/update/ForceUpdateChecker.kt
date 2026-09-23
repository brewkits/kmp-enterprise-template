package com.kmp.base.core.common.update

import com.kmp.base.core.logger.AppLogger

/**
 * Force Update policy contract, driven by a server-side configuration source
 * (e.g. Firebase Remote Config, custom endpoint).
 *
 * Unlike [InAppUpdateManager] which relies on Play Store / App Store availability signals,
 * this mechanism allows the backend to **mandate** an update for critical security patches
 * or breaking API changes — regardless of what the store thinks.
 *
 * ## Typical flow:
 * ```
 * App starts
 *   └─ ForceUpdateChecker.check()
 *        ├─ BLOCK: show non-dismissable dialog → user must update
 *        ├─ RECOMMEND: show dismissable dialog → user can skip
 *        └─ NONE: proceed normally
 * ```
 *
 * ## Backend contract (example Remote Config keys):
 * ```json
 * {
 *   "min_supported_version_code": 120,
 *   "recommended_version_code": 130,
 *   "force_update_message": "A critical security update is required."
 * }
 * ```
 */
interface ForceUpdateChecker {
    suspend fun check(currentVersionCode: Int): ForceUpdateResult
}

sealed class ForceUpdateResult {
    /** App is on a supported version — proceed normally. */
    data object None : ForceUpdateResult()

    /**
     * A recommended update is available. Show a dismissable prompt.
     * User can ignore and continue using the app.
     */
    data class Recommended(
        val latestVersionCode: Int,
        val message: String = "A new version is available. Please update for the best experience."
    ) : ForceUpdateResult()

    /**
     * The app version is below the minimum supported threshold.
     * Show a **non-dismissable** dialog. Block all app functionality until updated.
     *
     * Triggered when a critical security vulnerability is patched in a newer version,
     * or when a breaking API change makes the current version incompatible.
     */
    data class ForceUpdate(
        val minRequiredVersionCode: Int,
        val message: String = "A critical update is required to continue using this app."
    ) : ForceUpdateResult()

    /** Remote Config fetch failed (network unavailable or config not initialized). */
    data class CheckFailed(
        val cause: Throwable
    ) : ForceUpdateResult()
}

/**
 * Default no-op implementation — returns [ForceUpdateResult.None] always.
 *
 * Replace in your DI module with a real implementation backed by Firebase Remote Config
 * or your own endpoint once your backend supports force-update signals.
 *
 * Example Firebase Remote Config implementation:
 * ```kotlin
 * class FirebaseForceUpdateChecker(
 *     private val remoteConfig: FirebaseRemoteConfig
 * ) : ForceUpdateChecker {
 *     override suspend fun check(currentVersionCode: Int): ForceUpdateResult {
 *         return try {
 *             remoteConfig.fetchAndActivate().await()
 *             val minVersion = remoteConfig.getLong("min_supported_version_code").toInt()
 *             val recommendedVersion = remoteConfig.getLong("recommended_version_code").toInt()
 *             val message = remoteConfig.getString("force_update_message")
 *             when {
 *                 currentVersionCode < minVersion -> ForceUpdateResult.ForceUpdate(minVersion, message)
 *                 currentVersionCode < recommendedVersion -> ForceUpdateResult.Recommended(recommendedVersion)
 *                 else -> ForceUpdateResult.None
 *             }
 *         } catch (e: Exception) {
 *             ForceUpdateResult.CheckFailed(e)
 *         }
 *     }
 * }
 * ```
 */
class NoOpForceUpdateChecker : ForceUpdateChecker {
    override suspend fun check(currentVersionCode: Int): ForceUpdateResult {
        AppLogger.d("ForceUpdateChecker", "No-op check — returning None")
        return ForceUpdateResult.None
    }
}
