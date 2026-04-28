# Research Blueprint: High-Performance KMP Core (Alpha)

This document details the engineering research and experimental patterns implemented in the `kmp_base` alpha framework to evaluate stability and performance.

## 1. Reactive State Management (Internal MVI)
We implemented a custom `BaseMviViewModel` instead of using 3rd-party libraries to achieve zero-overhead and maximum control.

### Sequential Intent Processing
- **Problem**: Concurrent UI actions causing race conditions in state updates.
- **Solution**: Used a `Channel(BUFFERED)` combined with `receiveAsFlow().collect { ... }`. 
- **Mechanism**: While Intents are *dispatched* concurrently from the UI, they are *processed* sequentially in the ViewModel. This guarantees that `State` transitions are atomic and predictable without needing complex global locks.

### Performance-First Persistence
- **Mechanism**: State saving (`saveState`) is integrated with `SavedStateHandle`. 
- **⚠️ Android Constraint**: `saveState()` runs **synchronously on the Main Thread** because Android's `onSaveInstanceState()` framework callback is synchronous by design. 
- **Optimization**: To maintain 60/120fps, the system enforces a **50KB JSON cap** on serialized state. If your state approaches this limit, it will cause measurable jank (~2-5ms per 10KB). 
- **The Lean State Policy**: Developers are strictly required to store only IDs, cursors, or minimal metadata in the `State`. Massive lists (chat history, stock tickers) must be excluded from serialization to keep UI transitions smooth.

---

## 2. Advanced Mobile Security
Security is baked into the core, not added as an afterthought.

### Memory-Safe Native Crypto (iOS/Android)
- **Android**: Uses `AES-GCM-256` (Industry Standard).
- **iOS**: Uses `AES-CBC-256` via Apple's `CommonCrypto`.
- **Critical Innovation**: Implemented **Memory Pinning** using `.usePinned { ... }` and `addressOf(0)`. This prevents the Kotlin Garbage Collector from moving memory blocks while the C-based encryption engine is reading them, eliminating a common source of random crashes in KMP security modules.
- **Strict Error Policy**: The system follows a "Fail-Fast" security principle. It throws explicit `Exceptions` instead of returning "dummy" or "original" text on failure, preventing UI data leakage.

### Network Integrity
- **Isolated Token Client**: Uses a separate `HttpClient` for token refresh to prevent "circular 401" deadlocks.
- **Strict Certificate Pinning**: Dynamic SSL Pinning support based on the environment, protecting against MITM attacks in sensitive regions.

---

## 3. Platform Interoperability
The core is "Native-Friendly," making it a Hub for both Compose and SwiftUI.

- **The Gold Bridge**: `NativeViewModelBridge` provides a Service Locator pattern for Swift, allowing iOS developers to resolve ViewModels in one line.
- **SKIE Integration**: Optimized for SKIE to provide native-like `AsyncSequence` and `Swift Enums` support, making Kotlin code feel like Swift.
