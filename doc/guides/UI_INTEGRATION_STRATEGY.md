# UI Integration Strategy: Native vs. Compose Multiplatform

This project is designed with a **UI-Agnostic Core**. You can choose to use Compose Multiplatform for maximum code sharing, or Native UI (SwiftUI & Jetpack Compose) for maximum performance and platform fidelity.

---

## 1. Approach: Compose Multiplatform (Current)
Used when you want to write UI **once** and run on both Android and iOS.

- **Location:** `composeApp/` module.
- **State Handling:** `val state by viewModel.state.collectAsState()`
- **Navigation:** Handled via shared logic in `UiAction.Navigate`.

---

## 2. Approach: Native UI (SwiftUI & Android Native)
Used when you need platform-specific features, complex animations, or match strict platform design systems.

### A. iOS Integration (SwiftUI)
Thanks to **SKIE**, Kotlin's `StateFlow` is converted to `AsyncSequence` in Swift.

**How to get the ViewModel in Swift:**
```swift
import shared

// Use the NativeViewModelBridge
let viewModel = NativeViewModelBridge.shared.getViewModel(clazz: LoginViewModel.self) as! LoginViewModel
```

**How to observe State in SwiftUI:**
```swift
// Example SwiftUI View
struct LoginView: View {
    @ObservedObject var stateObserver: ObservableState<LoginState>
    
    var body: some View {
        VStack {
            if stateObserver.state.isLoading {
                ProgressView()
            }
            Button("Login") {
                viewModel.onAction(LoginAction.Login()) // Using the Native Bridge
            }
        }
    }
}
```

### B. Android Native (Jetpack Compose Native)
Simply use the same ViewModels in a standard Android module.

**Usage:**
```kotlin
@Composable
fun AndroidNativeLogin(viewModel: LoginViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // ... Render UI
}
```

---

## 3. Comparison Matrix

| Feature | Compose Multiplatform | Native UI (SwiftUI/Compose) |
| :--- | :--- | :--- |
| **Development Speed** | 🚀 Very Fast (One UI) | 🐢 Slower (Two UIs) |
| **UX Fidelity** | Good (Material/Cupertino) | 🏆 Native (100% Platform standard) |
| **Code Sharing** | ~95% | ~70% (Shared Logic only) |
| **Customization** | Shared across platforms | Platform-specific APIs allowed |

---

## 4. How to Switch?
1.  **Business Logic:** Keep all Feature modules (`feature:login`, etc.) as they are.
2.  **UI Layer:** Create your SwiftUI files in `iosApp` and Jetpack Compose files in `composeApp` (or a new module).
3.  **Bridge:** Use `NativeViewModelBridge` to connect your Native views to the shared Kotlin ViewModels.
