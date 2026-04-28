import ComposeApp

extension NativeCancellable {

    /// Registers this cancellable with a ViewModel so it is automatically
    /// cancelled when `viewModel.clear()` is called (i.e., on screen deinit).
    ///
    /// Without this, every `.subscribe(...)` call leaks the underlying coroutine
    /// scope if the caller drops the `NativeCancellable` reference without calling `.cancel()`.
    ///
    /// Usage:
    /// ```swift
    /// viewModel.state.asNativeStateFlow()
    ///     .subscribe(onEach: { state in self.render(state) }, onCompletion: { _ in })
    ///     .stored(in: viewModel)
    /// ```
    ///
    /// - Returns: `self` for call chaining.
    @discardableResult
    func stored(in viewModel: SubscriptionTracker) -> NativeCancellable {
        viewModel.trackSubscription(cancellable: self)
        return self
    }
}
