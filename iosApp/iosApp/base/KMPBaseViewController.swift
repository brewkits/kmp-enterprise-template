import UIKit
import ComposeApp

/// Base UIViewController for all screens backed by a KMP ViewModel.
///
/// Guarantees `viewModel.clear()` is called on `deinit`, preventing the most common
/// category of KMP memory leaks: a ViewModel whose coroutine scope outlives the screen
/// because the iOS side forgot to call `clear()`.
///
/// Usage:
/// ```swift
/// class LoginViewController: KMPBaseViewController<LoginViewModel> {
///     override func viewDidLoad() {
///         super.viewDidLoad()
///         // Subscribe to state — stored(in: viewModel) ensures auto-cancel on clear()
///         self.kmp.subscribe(viewModel.state.asNativeStateFlow()) { this, state in
///             this.render(state)
///         }
///         .stored(in: viewModel)
///     }
/// }
/// ```
class KMPBaseViewController<VM: SubscriptionTracker>: UIViewController {

    let viewModel: VM

    init(viewModel: VM) {
        self.viewModel = viewModel
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Use init(viewModel:)") }

    deinit {
        viewModel.clear()
    }
}
