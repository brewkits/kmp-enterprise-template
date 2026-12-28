import SwiftUI
import UIKit

/// iOS counterpart of Android's FLAG_SECURE (see MainActivity), on the same flavors.
///
/// Android blocks screenshots, recording and the recents thumbnail with one window flag. iOS has
/// no equivalent API, so this combines three measures:
/// 1. App switcher: a cover is shown whenever the scene is not active, so the snapshot iOS takes
///    for the switcher never contains account data.
/// 2. Recording, AirPlay and mirroring: a cover is shown while the screen is being captured.
/// 3. Screenshots: content is hosted inside the canvas a secure `UITextField` renders into. iOS
///    leaves that layer out of screenshots and recordings, so they come out blank. This relies on
///    UIKit's internal view layout; if it is not found the content is hosted normally (1 and 2
///    still apply) and a message is logged.
enum ScreenShield {
    /// Hosts `content` in a capture-proof container when protection is on.
    static func makeContainer(for content: UIViewController, enabled: Bool) -> UIViewController {
        enabled ? SecureHostingController(content: content) : content
    }
}

/// Cover shown in the app switcher and while the screen is captured.
struct PrivacyCoverView: View {
    var body: some View {
        ZStack {
            Color(uiColor: .systemBackground).ignoresSafeArea()
            Image(systemName: "lock.shield")
                .font(.system(size: 56, weight: .regular))
                .foregroundStyle(.secondary)
                .accessibilityHidden(true)
        }
    }
}

/// Observes what has to hide the content: an inactive scene or a captured screen.
final class ScreenCaptureObserver: ObservableObject {
    @Published private(set) var isCaptured: Bool = false
    private var token: NSObjectProtocol?

    init() {
        isCaptured = Self.currentlyCaptured()
        token = NotificationCenter.default.addObserver(
            forName: UIScreen.capturedDidChangeNotification,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            self?.isCaptured = Self.currentlyCaptured()
        }
    }

    deinit {
        if let token { NotificationCenter.default.removeObserver(token) }
    }

    private static func currentlyCaptured() -> Bool {
        UIApplication.shared.connectedScenes
            .compactMap { ($0 as? UIWindowScene)?.screen }
            .contains { $0.isCaptured }
    }
}

/// Puts the child's view inside the secure text field's canvas so screenshots and recordings
/// render it blank.
final class SecureHostingController: UIViewController {
    private let content: UIViewController
    private let secureField = UITextField()

    /// Whether the content is inside the capture-proof canvas (false after the fallback).
    private(set) var isCaptureProof = false

    init(content: UIViewController) {
        self.content = content
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func loadView() {
        secureField.isSecureTextEntry = true
        // The secure canvas is the field's first subview. Detach it and use it as this
        // controller's view; the field itself is never shown or focused.
        if let canvas = secureField.subviews.first {
            canvas.subviews.forEach { $0.removeFromSuperview() }
            canvas.isUserInteractionEnabled = true
            canvas.backgroundColor = .clear
            view = canvas
            isCaptureProof = true
        } else {
            NSLog("ScreenShield: secure canvas not found; screenshots are not blocked on this iOS version")
            view = UIView()
        }
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        addChild(content)
        content.view.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(content.view)
        NSLayoutConstraint.activate([
            content.view.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            content.view.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            content.view.topAnchor.constraint(equalTo: view.topAnchor),
            content.view.bottomAnchor.constraint(equalTo: view.bottomAnchor),
        ])
        content.didMove(toParent: self)
    }
}
