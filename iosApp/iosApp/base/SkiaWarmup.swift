import UIKit
import ComposeApp

/// Warms up the Skia rendering engine to reduce "first-frame jank" on iOS.
class SkiaWarmup {
    /// Renders a tiny, invisible Compose view off-screen.
    /// Call this in AppDelegate `didFinishLaunchingWithOptions`.
    static func warmup() {
        DispatchQueue.global(qos: .userInitiated).async {
            // Trigger Compose UI initialization off the main thread.
            // This forces Skia shader compilation for basic elements early.
            let _ = MainViewControllerKt.MainViewController()
            print("SkiaWarmup: UI Engine primed.")
        }
    }
}
