import SwiftUI
import ComposeApp
import Foundation
// import FirebaseCore // Uncomment after adding Firebase iOS SDK via Swift Package Manager

class AppDelegate: NSObject, UIApplicationDelegate {
  func application(_ application: UIApplication,
                   didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey : Any]? = nil) -> Bool {
    // FirebaseApp.configure() // Uncomment after adding Firebase iOS SDK
    return true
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