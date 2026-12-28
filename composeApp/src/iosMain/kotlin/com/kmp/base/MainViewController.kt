package com.kmp.base

import androidx.compose.ui.window.ComposeUIViewController
import com.kmp.base.app.App
import com.kmp.base.app.DeepLinkInbox
import com.kmp.base.core.common.privacy.PrivacyConsent
import com.kmp.base.privacy.crashReportChoice
import com.kmp.base.push.PushRegistrar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.qualifier.named
import kotlin.native.Platform

fun MainViewController() = ComposeUIViewController { App() }

/**
 * Handle a deep link URI from Swift.
 *
 * Call this from `application(_:open:options:)` and
 * `application(_:continue:restorationHandler:)` (Universal Links) in `AppDelegate` /
 * `SceneDelegate`:
 *
 * ```swift
 * func application(_ app: UIApplication, open url: URL, options: [...]) -> Bool {
 *     MainViewControllerKt.handleDeepLink(uri: url.absoluteString)
 *     return true
 * }
 * ```
 *
 * SKIE converts this to a clean Swift function call — no ObjC bridging boilerplate needed.
 */
fun handleDeepLink(uri: String) {
    // Through the inbox, not get<AppViewModel>(): AppViewModel is a Koin viewModel {} definition,
    // so get() here would build a new, unobserved instance and the link would be lost.
    object : KoinComponent {
        fun resolve(): DeepLinkInbox = get()
    }.resolve().post(uri)
}

/**
 * Call with the token the backend sends pushes to: the APNs device token as hex, or the FCM token
 * when the app is built with Firebase (FirebaseSupport.swift).
 */
fun onPushToken(token: String) {
    object : KoinComponent {
        fun resolve(): PushRegistrar = get()
    }.resolve().onNewToken(token)
}

/**
 * Tells an SDK added in Swift whether it may send crash reports: now, and whenever the user
 * changes the answer. Not called before the stored choice is read.
 */
fun observeCrashReportConsent(onChange: (Boolean) -> Unit) {
    val bridge = object : KoinComponent {
        fun consent(): PrivacyConsent = get()

        fun scope(): CoroutineScope = get(named("app_scope"))
    }
    bridge
        .consent()
        .crashReportChoice()
        .onEach(onChange)
        .launchIn(bridge.scope())
}

/**
 * Initialize KmpWorkManager and register workers for iOS.
 *
 * Call this from `application(_:didFinishLaunchingWithOptions:)` in `AppDelegate`:
 * ```swift
 * MainViewControllerKt.setupWorkManager()
 * ```
 */
fun setupWorkManager() {
    // dev.brewkits.kmpworkmanager.background.domain.KmpWorkManager.init {
    //    registerWorker("AppSyncWorker") { com.kmp.base.core.common.worker.AppSyncWorker() }
    // }
}

/**
 * Handle memory warning from iOS.
 * Call this from UIApplication.didReceiveMemoryWarningNotification.
 */
fun onMemoryWarning() {
    // In a real app, clear image caches (e.g. Coil, Kamel),
    // or tell repositories to release in-memory data.
    com.kmp.base.core.logger.AppLogger
        .w("MainViewController", "Memory warning received")
}

/**
 * Whether the iOS screen shield (app-switcher cover, capture cover, screenshot-proof layer) is
 * on. Same rule as Android's FLAG_SECURE in MainActivity: every flavor except dev and demo.
 */
@OptIn(kotlin.experimental.ExperimentalNativeApi::class)
fun isScreenProtectionEnabled(): Boolean {
    // QA hook, debug builds only: launch with `-ScreenShieldForceOn YES` to try the shield on
    // the demo backend.
    if (Platform.isDebugBinary &&
        platform.Foundation.NSUserDefaults.standardUserDefaults
            .boolForKey("ScreenShieldForceOn")
    ) {
        return true
    }
    val flavor = object : KoinComponent {
        fun resolve(): com.kmp.base.core.network.Environment = get()
    }.resolve().flavor
    return flavor != com.kmp.base.core.network.AppFlavor.DEV && flavor != com.kmp.base.core.network.AppFlavor.DEMO
}
