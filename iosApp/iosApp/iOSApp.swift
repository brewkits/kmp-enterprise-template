import SwiftUI
import ComposeApp
import Foundation
import MetricKit
import UserNotifications

/// Hands crash diagnostics from MetricKit to the shared code, which sends them with consent.
/// They cover what the Kotlin exception hook cannot: signals, and Swift or Objective-C crashes.
final class CrashDiagnosticsSubscriber: NSObject, MXMetricManagerSubscriber {
  func didReceive(_ payloads: [MXDiagnosticPayload]) {
    for payload in payloads where !(payload.crashDiagnostics ?? []).isEmpty {
      guard let json = String(data: payload.jsonRepresentation(), encoding: .utf8) else { continue }
      IosCrashReportingKt.onNativeCrashDiagnostic(json: json)
    }
  }
}

class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
  private let crashDiagnostics = CrashDiagnosticsSubscriber()

  func application(_ application: UIApplication,
                   didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey : Any]? = nil) -> Bool {
    // Set before launch finishes, so a tap that launched the app is delivered too.
    UNUserNotificationCenter.current().delegate = self
    MXMetricManager.shared.add(crashDiagnostics)
    FirebaseSupport.start()

    // BGTaskScheduler requires every launch handler to be registered before the app finishes
    // launching; registering later throws. BackgroundSyncManager was fully implemented but
    // register() was never called from anywhere, so background sync could not run on iOS —
    // the mirror image of the Android side, where the worker was never constructed.
    BackgroundSyncManager.shared.register()
    return true
  }

  // Needs the Push Notifications capability (aps-environment) on the signing profile; without it
  // iOS calls the failure method instead and the app simply has no push token.
  func application(_ application: UIApplication,
                   didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
    // With Firebase the backend needs Firebase's token for this device, not Apple's.
    if FirebaseSupport.exchange(apnsToken: deviceToken) { return }
    MainViewControllerKt.onPushToken(token: deviceToken.map { String(format: "%02x", $0) }.joined())
  }

  func application(_ application: UIApplication,
                   didFailToRegisterForRemoteNotificationsWithError error: Error) {
    NSLog("Remote notification registration failed: %@", error.localizedDescription)
  }

  // A notification arriving while the app is open is still shown, as a banner.
  func userNotificationCenter(_ center: UNUserNotificationCenter,
                              willPresent notification: UNNotification,
                              withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
    completionHandler([.banner, .sound, .list])
  }

  // A tap opens what the push points at, through the shared DeepLinkRouter (auth guard and app
  // lock included), exactly like a kmpbase:// link. Same "deepLink" key as on Android.
  func userNotificationCenter(_ center: UNUserNotificationCenter,
                              didReceive response: UNNotificationResponse,
                              withCompletionHandler completionHandler: @escaping () -> Void) {
    if let link = response.notification.request.content.userInfo["deepLink"] as? String {
      MainViewControllerKt.handleDeepLink(uri: link)
    }
    completionHandler()
  }
}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate
    @Environment(\.scenePhase) private var scenePhase

    init() {
        // Initialize Koin at the very beginning of the app lifecycle
        KoinKt.doInitKoin()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
        // The scene lifecycle does not call UIApplicationDelegate.applicationDidEnterBackground,
        // so the refresh request is submitted from here. The task handler re-submits itself.
        .onChange(of: scenePhase) { _, phase in
            if phase == .background {
                BackgroundSyncManager.shared.scheduleAppRefresh()
            }
        }
    }
}
