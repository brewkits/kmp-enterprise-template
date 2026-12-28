import ComposeApp
import Foundation

// Firebase on iOS is optional: this file does nothing until the Firebase package is added to the
// project (doc/guides/IOS_FIREBASE.md). Without it, push goes straight through APNs and crash
// reports go to the app's own backend.
#if canImport(FirebaseCore) && canImport(FirebaseCrashlytics) && canImport(FirebaseMessaging)
import FirebaseCore
import FirebaseCrashlytics
import FirebaseMessaging

enum FirebaseSupport {
  static func start() {
    // configure() stops the app when the file is missing, for example in a fresh clone.
    guard Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil else {
      NSLog("Firebase is off: GoogleService-Info.plist is not in the app")
      return
    }
    FirebaseApp.configure()
    // Info.plist keeps collection off; only the user's choice turns it on.
    MainViewControllerKt.observeCrashReportConsent { allowed in
      Crashlytics.crashlytics().setCrashlyticsCollectionEnabled(allowed.boolValue)
    }
  }

  /// Trades Apple's token for Firebase's. False when Firebase is off.
  static func exchange(apnsToken: Data) -> Bool {
    guard FirebaseApp.app() != nil else { return false }
    Messaging.messaging().apnsToken = apnsToken
    Messaging.messaging().token { token, error in
      if let token {
        MainViewControllerKt.onPushToken(token: token)
      } else {
        NSLog("No FCM token: %@", error?.localizedDescription ?? "unknown error")
      }
    }
    return true
  }
}
#else
enum FirebaseSupport {
  static func start() {}
  static func exchange(apnsToken: Data) -> Bool { false }
}
#endif
