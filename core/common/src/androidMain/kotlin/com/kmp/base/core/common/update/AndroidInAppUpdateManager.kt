package com.kmp.base.core.common.update

import android.app.Activity
import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability as PlayUpdateAvailability
import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private const val TAG = "InAppUpdateManager"

/**
 * Android implementation of [InAppUpdateManager] using the Play Core In-App Update API.
 *
 * Register this in `androidModule` and inject the hosting `Activity` reference via
 * `currentActivity` at call site (e.g. from a WeakReference in MainActivity).
 *
 * Usage in SettingViewModel or App startup:
 * ```kotlin
 * launchEffect {
 *     when (val result = inAppUpdateManager.checkForUpdate()) {
 *         is UpdateAvailability.FlexibleUpdateAvailable -> showUpdateBanner()
 *         is UpdateAvailability.ImmediateUpdateRequired -> startUpdate()
 *         else -> Unit
 *     }
 * }
 * ```
 */
class AndroidInAppUpdateManager(
    private val context: Context,
    private val activityProvider: () -> Activity?,
) : InAppUpdateManager {
    private val playUpdateManager by lazy { AppUpdateManagerFactory.create(context) }

    override suspend fun checkForUpdate(): UpdateAvailability =
        suspendCancellableCoroutine { cont ->
            playUpdateManager.appUpdateInfo
                .addOnSuccessListener { info ->
                    val result = when (info.updateAvailability()) {
                        PlayUpdateAvailability.UPDATE_AVAILABLE -> {
                            val vc = info.availableVersionCode()
                            if (info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                                UpdateAvailability.ImmediateUpdateRequired(vc, vc.toString())
                            } else {
                                UpdateAvailability.FlexibleUpdateAvailable(vc, vc.toString())
                            }
                        }

                        else -> {
                            UpdateAvailability.UpToDate
                        }
                    }
                    AppLogger.d(TAG, "Update check result: $result")
                    cont.resume(result)
                }.addOnFailureListener { e ->
                    AppLogger.w(TAG, "Update check failed", e)
                    cont.resume(UpdateAvailability.CheckFailed(e))
                }
        }

    override suspend fun startUpdate() {
        val activity = activityProvider() ?: run {
            AppLogger.w(TAG, "startUpdate called with no active Activity")
            return
        }
        playUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (info.updateAvailability() == PlayUpdateAvailability.UPDATE_AVAILABLE) {
                    val updateType = if (info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                        AppUpdateType.IMMEDIATE
                    } else {
                        AppUpdateType.FLEXIBLE
                    }
                    playUpdateManager.startUpdateFlow(
                        info,
                        activity,
                        AppUpdateOptions.newBuilder(updateType).build(),
                    )
                }
            }
    }
}
