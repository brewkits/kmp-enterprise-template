import SwiftUI
import ComposeApp
import Foundation
// import FirebaseCore // Uncomment after adding Firebase iOS SDK via Swift Package Manager

class AppDelegate: NSObject, UIApplicationDelegate {
  func application(_ application: UIApplication,
                   didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey : Any]? = nil) -> Bool {
    // FirebaseApp.configure() // Uncomment after adding Firebase iOS SDK

    // BGTaskScheduler requires every launch handler to be registered before the app finishes
    // launching; registering later throws. BackgroundSyncManager was fully implemented but
    // register() was never called from anywhere, so background sync could not run on iOS —
    // the mirror image of the Android side, where the worker was never constructed.
    BackgroundSyncManager.shared.register()
    return true
  }

  func applicationDidEnterBackground(_ application: UIApplication) {
    // BGAppRefreshTaskRequest can only be submitted from the background; the handler also
    // re-submits itself so the chain continues after the first run.
    BackgroundSyncManager.shared.scheduleAppRefresh()
  }
}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate

    init() {
        // Initialize Koin at the very beginning of the app lifecycle
        KoinKt.doInitKoin()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
