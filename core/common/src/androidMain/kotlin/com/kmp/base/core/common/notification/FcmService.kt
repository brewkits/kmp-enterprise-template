package com.kmp.base.core.common.notification

import com.kmp.base.core.logger.AppLogger

/**
 * Firebase Cloud Messaging service stub.
 *
 * TO ACTIVATE:
 * 1. Add `google-services.json` to `composeApp/`.
 * 2. Add Firebase Messaging dependency to `composeApp/build.gradle.kts`:
 *    ```kotlin
 *    implementation("com.google.firebase:firebase-messaging-ktx:24.0.0")
 *    ```
 * 3. Apply the Google Services plugin in root `build.gradle.kts`:
 *    ```kotlin
 *    id("com.google.gms.google-services") version "4.4.0" apply false
 *    ```
 * 4. Uncomment the class body below and extend `FirebaseMessagingService`.
 * 5. Register in `AndroidManifest.xml`:
 *    ```xml
 *    <service android:name=".notification.FcmService" android:exported="false">
 *        <intent-filter>
 *            <action android:name="com.google.firebase.MESSAGING_EVENT" />
 *        </intent-filter>
 *    </service>
 *    ```
 *
 * Uncomment when Firebase is configured:
 * ```kotlin
 * class FcmService : FirebaseMessagingService() {
 *     override fun onNewToken(token: String) {
 *         AppLogger.d("FcmService", "New FCM token: $token")
 *         // Backend integration: Send token to your backend API via a Repository
 *     }
 *
 *     override fun onMessageReceived(message: RemoteMessage) {
 *         val payload = PushPayload(
 *             id       = message.messageId ?: "",
 *             title    = message.notification?.title,
 *             body     = message.notification?.body,
 *             deepLink = message.data["deep_link"],
 *             data     = message.data,
 *             type     = PushType.fromString(message.data["type"])
 *         )
 *         // Inject dispatcher from Koin and route
 *         val dispatcher = KoinPlatform.getKoin().get<PushNotificationDispatcher>()
 *         dispatcher.dispatch(payload)
 *     }
 * }
 * ```
 */
object FcmServiceStub {
    fun logSetupRequired() {
        AppLogger.w("FcmService", "FCM not configured — add google-services.json to activate push notifications.")
    }
}
