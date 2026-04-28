package com.kmp.base.core.notifications

import com.kmp.base.core.logger.AppLogger

/**
 * Android implementation of [PushTokenProvider] backed by Firebase Cloud Messaging.
 *
 * ## Setup (once per project)
 * 1. Add `google-services.json` to `composeApp/` (download from Firebase Console).
 * 2. Apply the plugin in `composeApp/build.gradle.kts`:
 *    ```kotlin
 *    id("com.google.gms.google-services")
 *    ```
 * 3. Add to `composeApp` dependencies:
 *    ```kotlin
 *    implementation("com.google.firebase:firebase-messaging-ktx:24.1.0")
 *    ```
 * 4. Register the [FcmService] in `AndroidManifest.xml`:
 *    ```xml
 *    <service android:name=".core.notifications.FcmService"
 *        android:exported="false">
 *      <intent-filter>
 *        <action android:name="com.google.firebase.MESSAGING_EVENT" />
 *      </intent-filter>
 *    </service>
 *    ```
 *
 * Until Firebase is configured, [getToken] returns `null` and logs a warning.
 */
actual class PushTokenProvider actual constructor() {
    actual suspend fun getToken(): String? {
        // TODO: replace with:
        // return com.google.firebase.messaging.FirebaseMessaging.getInstance()
        //     .token.await()
        AppLogger.w(TAG, "FCM not configured — google-services.json missing. Returning null token.")
        return null
    }

    actual suspend fun deleteToken() {
        // TODO: replace with:
        // com.google.firebase.messaging.FirebaseMessaging.getInstance().deleteToken().await()
        AppLogger.w(TAG, "FCM not configured — deleteToken() is a no-op.")
    }

    private companion object {
        private const val TAG = "PushTokenProvider"
    }
}
