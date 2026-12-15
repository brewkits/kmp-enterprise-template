package com.kmp.base

import androidx.compose.ui.window.ComposeUIViewController
import com.kmp.base.app.App
import com.kmp.base.app.DeepLinkInbox
import com.kmp.base.push.PushRegistrar
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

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
    // so get() here built a new, unobserved instance and every iOS deep link was lost.
    object : KoinComponent {
        fun resolve(): DeepLinkInbox = get()
    }.resolve().post(uri)
}

/** Call from `application(_:didRegisterForRemoteNotificationsWithDeviceToken:)` with the hex token. */
fun onApnsToken(hexToken: String) {
    object : KoinComponent {
        fun resolve(): PushRegistrar = get()
    }.resolve().onNewToken(hexToken)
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
    println("onMemoryWarning: Clearing Kotlin memory caches...")
}
