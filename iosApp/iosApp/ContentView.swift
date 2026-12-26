import SwiftUI
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        ScreenShield.makeContainer(
            for: MainViewControllerKt.MainViewController(),
            enabled: MainViewControllerKt.isScreenProtectionEnabled()
        )
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
    
    // Proper hook to dismantle references if needed to avoid memory leaks
    static func dismantleUIViewController(_ uiViewController: UIViewController, coordinator: ()) {
        // Any specific cleanup for Compose side if needed
    }
}

struct ContentView: View {
    @Environment(\.scenePhase) private var scenePhase
    @StateObject private var capture = ScreenCaptureObserver()
    private let isProtected = MainViewControllerKt.isScreenProtectionEnabled()

    /// Hide everything while iOS may snapshot or capture the screen (see ScreenShield).
    private var showsCover: Bool { isProtected && (scenePhase != .active || capture.isCaptured) }

    var body: some View {
        ZStack {
            content
            if showsCover {
                PrivacyCoverView().transition(.opacity)
            }
        }
    }

    private var content: some View {
        ComposeView()
            // Edge to edge, as on Android: the Compose screens pad for the status bar, home
            // indicator and keyboard themselves (WindowInsets). Respecting the safe area here
            // as well left white bands above and below every screen.
            .ignoresSafeArea()
            // kmpbase:// links (registered in Info.plist CFBundleURLTypes). Nothing called
            // handleDeepLink before, so deep links never reached the shared router on iOS.
            .onOpenURL { url in
                MainViewControllerKt.handleDeepLink(uri: url.absoluteString)
            }
            .onReceive(NotificationCenter.default.publisher(for: UIApplication.didReceiveMemoryWarningNotification)) { _ in
                // Handle low memory warning effectively
                MainViewControllerKt.onMemoryWarning()
            }
    }
}