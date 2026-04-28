import UIKit
import SwiftUI
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
    
    // Proper hook to dismantle references if needed to avoid memory leaks
    // Compose Multiplatform 1.6+ handles its internal cleanup nicely,
    // but this prevents local Swift coordinator leaks if implemented later.
    static func dismantleUIViewController(_ uiViewController: UIViewController, coordinator: ()) {
        // Any custom local observer or listener unregistration goes here
    }
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea(.keyboard) // Ignore only keyboard, or let Compose handle safe areas correctly
            .onReceive(NotificationCenter.default.publisher(for: UIApplication.didReceiveMemoryWarningNotification)) { _ in
                // Handle low memory warning effectively
                MainViewControllerKt.onMemoryWarning()
            }
    }
}
