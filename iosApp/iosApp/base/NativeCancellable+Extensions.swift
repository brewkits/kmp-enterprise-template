import ComposeApp
import Foundation

/// A wrapper that enables safe KMP Flow subscriptions with automatic weak capture.
/// This triệt tiêu hoàn toàn rủi ro Human Error (quên [weak self]).
public struct KMPSubscription<Target: AnyObject> {
    private weak var target: Target?
    
    public init(_ target: Target) {
        self.target = target
    }
    
    /// Subscribes to a NativeFlow with automatic weak capture of the target.
    /// - Parameters:
    ///   - flow: The NativeFlow (or NativeStateFlow) from KMP.
    ///   - onEach: Closure called for each emitted value.
    /// - Returns: A NativeCancellable handle.
    @discardableResult
    public func subscribe<Item>(
        _ flow: Any,
        onEach: @escaping (Target, Item) -> Void
    ) -> NativeCancellable {
        // Use unsafe cast to bypass Swift's generic ObjC extension limitations.
        guard let nativeFlow = flow as? NativeFlow<AnyObject> else {
            fatalError("Object passed is not a NativeFlow")
        }
        
        // swiftlint:disable:next ban_unsafe_kmp_subscribe
        return nativeFlow.subscribe(onEach: { [weak target] item in
            guard let target = target, let typedItem = item as? Item else { return }
            onEach(target, typedItem)
        }, onCompletion: { _ in })
    }
}

extension NSObject {
    /// Entry point for safe KMP subscriptions.
    /// Usage: `self.kmp.subscribe(viewModel.state) { this, state in ... }`
    public var kmp: KMPSubscription<NSObject> { KMPSubscription(self) }
}

extension NativeCancellable {
    /// Registers this cancellable with a ViewModel so it is automatically
    /// cancelled khi `viewModel.clear()` được gọi.
    @discardableResult
    public func stored(in viewModel: SubscriptionTracker) -> NativeCancellable {
        viewModel.trackSubscription(cancellable: self)
        return self
    }
}