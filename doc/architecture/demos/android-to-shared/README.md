# Demo: Android → Shared (Direct JVM Access)

## 📋 Description
This demo illustrates how Android calls into the Shared Module through:
1. **Zero-overhead interop**: Since both are on the JVM, calls are direct and extremely fast.
2. **ViewModel Sharing**: Using the same business logic for both platforms.
3. **Reactive state**: Observing `StateFlow` from Compose.

## 🎯 Objectives
1. Understand zero-overhead interop on the JVM.
2. Share `ViewModel` and business logic.
3. Handle state management with `StateFlow` and Compose.
4. Correct use of `sealed classes` for UI state.
5. Inject Android `Context` into the Shared Module.

## 📁 Demo Files
- `LoginViewModel.kt`: Shared business logic (commonMain).
- `LoginScreen.kt`: Android UI calling the shared ViewModel.
- `AndroidAuthRepository.kt`: Android-specific implementation of a shared interface.

## 🔍 Key Points
### 1. DI Configuration
```kotlin
// In your Android Application class
startKoin {
    androidContext(this@MyApplication)
    modules(sharedModule, platformModule)
}
```

### 2. Observing State
```kotlin
val state by viewModel.uiState.collectAsStateWithLifecycle()
```
