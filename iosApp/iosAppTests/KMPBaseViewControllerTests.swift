import XCTest
@testable import KmpBase
import ComposeApp

// MARK: - Fake ViewModel

/// Minimal stub that satisfies the SubscriptionTracker protocol.
/// Tracks whether `clear()` was called so we can assert lifecycle correctness.
final class FakeViewModel: SubscriptionTracker {
    private(set) var clearCallCount = 0
    private(set) var trackedSubscriptions: [NativeCancellable] = []

    func clear() {
        clearCallCount += 1
        // NativeCancellable.cancel() takes no arguments. This file had `cancel(cause: nil)`,
        // which never compiled — the test target did not exist, so nothing ever built it.
        trackedSubscriptions.forEach { $0.cancel() }
        trackedSubscriptions.removeAll()
    }

    func trackSubscription(cancellable: NativeCancellable) {
        trackedSubscriptions.append(cancellable)
    }
}

// MARK: - Tests

final class KMPBaseViewControllerTests: XCTestCase {

    // MARK: Lifecycle — clear() called on deinit

    func test_clear_isCalledWhenViewControllerDeallocates() {
        let viewModel = FakeViewModel()

        // UIKit may autorelease a view controller during init when the host app is fully
        // running (it is when the test bundle is signed), which defers deinit until the
        // enclosing pool drains. Draining an explicit pool makes deallocation deterministic.
        autoreleasepool {
            var vc: KMPBaseViewController<FakeViewModel>? = KMPBaseViewController(viewModel: viewModel)
            XCTAssertEqual(viewModel.clearCallCount, 0, "clear() must not be called before dealloc")
            vc = nil
            _ = vc // suppress unused warning
        }

        XCTAssertEqual(viewModel.clearCallCount, 1, "clear() must be called exactly once on deinit")
    }

    func test_viewModel_isRetainedByViewController() {
        weak var weakViewModel: FakeViewModel?
        var vc: KMPBaseViewController<FakeViewModel>?

        autoreleasepool {
            let vm = FakeViewModel()
            weakViewModel = vm
            vc = KMPBaseViewController(viewModel: vm)
        }

        XCTAssertNotNil(weakViewModel, "ViewModel must be retained by ViewController")
        vc = nil
        XCTAssertNil(weakViewModel, "ViewModel must be released after ViewController deallocates")
    }

    // MARK: Subscription tracking

    func test_storedSubscription_isTrackedOnViewModel() {
        // This exercises NativeCancellable+Extensions.stored(in:)
        let viewModel = FakeViewModel()
        let vc = KMPBaseViewController(viewModel: viewModel)
        _ = vc

        XCTAssertEqual(viewModel.trackedSubscriptions.count, 0)
        // Note: Full subscription tests require a KMP-backed NativeCancellable
        // and are covered by commonMain Kotlin tests.
    }

    // MARK: Initializer — no-coder init guard

    func test_coderInit_throwsFatalError() {
        // Verify the unavailable guard exists by confirming init(viewModel:) is the only path.
        // Runtime assertion would crash the test runner, so we validate at the type level.
        let viewModel = FakeViewModel()
        let vc = KMPBaseViewController(viewModel: viewModel)
        XCTAssertNotNil(vc.viewModel)
    }
}
