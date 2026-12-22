package com.kmp.base.core.common.update

import com.kmp.base.core.logger.AppLogger
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/**
 * iOS has no in-app update API like Play Core. [checkForUpdate] reports up-to-date; a forced
 * update is driven by Remote Config (MIN_APP_VERSION) and [startUpdate] opens the store page.
 *
 * @param storeUrl this app's App Store page (`https://apps.apple.com/app/id…`), or empty when
 *   no App Store id is configured. It used to be a hard-coded placeholder id, so every forced
 *   update sent users to someone else's app.
 */
class IosInAppUpdateManager(
    private val storeUrl: String,
) : InAppUpdateManager {
    override suspend fun checkForUpdate(): UpdateAvailability = UpdateAvailability.UpToDate

    override suspend fun startUpdate() {
        val url = storeUrl.takeIf { it.isNotEmpty() }?.let { NSURL.URLWithString(it) }
        if (url == null) {
            AppLogger.w("IosInAppUpdateManager", "No App Store id configured; cannot open the store page")
            return
        }
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any?>(), completionHandler = null)
    }
}
