package com.kmp.base.core.common.review

import android.app.Activity
import android.content.Context
import com.google.android.play.core.review.ReviewManagerFactory
import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private const val TAG = "InAppReviewManager"

/**
 * Android implementation via Google Play In-App Review API.
 *
 * Register in `androidModule`:
 * ```kotlin
 * single<InAppReviewManager> { AndroidInAppReviewManager(get(), { currentActivity }) }
 * ```
 * Trigger after positive events (successful trade, post-onboarding, etc.).
 * Google rate-limits the actual prompt display — calls are safe to make freely.
 */
class AndroidInAppReviewManager(
    private val context: Context,
    private val activityProvider: () -> Activity?,
) : InAppReviewManager {
    private val reviewManager by lazy { ReviewManagerFactory.create(context) }

    override suspend fun requestReview(): Boolean =
        suspendCancellableCoroutine { cont ->
            val activity = activityProvider()
            if (activity == null) {
                AppLogger.w(TAG, "Review flow request failed: No active Activity")
                cont.resume(false)
                return@suspendCancellableCoroutine
            }
            reviewManager
                .requestReviewFlow()
                .addOnCompleteListener { requestTask ->
                    if (!requestTask.isSuccessful) {
                        AppLogger.w(TAG, "Review flow request failed: ${requestTask.exception}")
                        cont.resume(false)
                        return@addOnCompleteListener
                    }
                    reviewManager
                        .launchReviewFlow(activity, requestTask.result)
                        .addOnCompleteListener { launchTask ->
                            if (launchTask.isSuccessful) {
                                AppLogger.d(TAG, "Review flow launched successfully")
                                cont.resume(true)
                            } else {
                                AppLogger.w(TAG, "Review flow launch failed: ${launchTask.exception}")
                                cont.resume(false)
                            }
                        }
                }
        }
}
