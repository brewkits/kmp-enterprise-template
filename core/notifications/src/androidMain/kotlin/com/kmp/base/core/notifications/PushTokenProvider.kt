package com.kmp.base.core.notifications

import com.google.firebase.messaging.FirebaseMessaging
import com.kmp.base.core.logger.AppLogger
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Android implementation of [PushTokenProvider] backed by Firebase Cloud Messaging.
 *
 * ## Setup (once per project)
 * 1. Add `google-services.json` to `composeApp/` (download from Firebase Console).
 * 2. The `com.google.gms.google-services` plugin is already applied in `composeApp`.
 * 3. [FcmService] is already registered in `composeApp/src/androidMain/AndroidManifest.xml`.
 *
 * Both methods previously returned `null` / did nothing with the real calls left in comments,
 * because `firebase-messaging` was not a dependency of this module — so push notifications
 * could never work on Android even though every other piece of the pipeline was in place.
 *
 * Results are bridged from Play Services' `Task` API with [suspendCancellableCoroutine] rather
 * than `kotlinx-coroutines-play-services`, to avoid pulling in another dependency for two calls.
 */
actual class PushTokenProvider actual constructor() {
    actual suspend fun getToken(): String? =
        suspendCancellableCoroutine { continuation ->
            FirebaseMessaging
                .getInstance()
                .token
                .addOnCompleteListener { task ->
                    if (!continuation.isActive) return@addOnCompleteListener
                    if (task.isSuccessful) {
                        continuation.resume(task.result)
                    } else {
                        // A missing/!invalid google-services.json shows up here. Returning null
                        // keeps the caller on its existing "no token" path instead of crashing.
                        AppLogger.e(TAG, "Failed to fetch FCM token", task.exception)
                        continuation.resume(null)
                    }
                }
        }

    actual suspend fun deleteToken() {
        suspendCancellableCoroutine { continuation ->
            FirebaseMessaging
                .getInstance()
                .deleteToken()
                .addOnCompleteListener { task ->
                    if (!continuation.isActive) return@addOnCompleteListener
                    if (!task.isSuccessful) {
                        AppLogger.e(TAG, "Failed to delete FCM token", task.exception)
                    }
                    // Resume regardless: a failed delete must not block logout.
                    continuation.resume(Unit)
                }
        }
    }

    private companion object {
        private const val TAG = "PushTokenProvider"
    }
}
