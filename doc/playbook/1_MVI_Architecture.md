# Playbook 1: MVI Architecture in KMP

## The Philosophy
We move away from the "God-ViewModel" pattern to a **Predictable, Testable, and Unidirectional** Data Flow.

## Core Concepts
- **Intent (UiAction)**: User interactions sent to the system.
- **State**: The single source of truth for the UI.
- **SideEffect**: Transient events (Navigation, Toasts, Analytics).
- **Reducer**: Pure function to calculate new State from old State.

## Why this is Alpha-Grade
1. **Consistency**: UI can only change when a Reducer is triggered. No more "where did this state come from?" bugs.
2. **Persistence**: Integration with `SavedStateHandle` ensures State survives process death on Android.
3. **Testability**: MVI is 100% testable without running any UI component. We can simulate user flows in milliseconds.

## Implementation Details (`BaseMviViewModel`)
The implementation is optimized for high-performance and zero-latency state updates.

- **Atomic State Updates**: We use `MutableStateFlow.update` directly within reducers. This ensures state transitions are atomic without requiring global mutexes that can cause UI jank or deadlocks.
- **Sequential Intent Processing**: ⚠️ **CRITICAL ARCHITECTURAL CHOICE**. Intents are processed ONE AT A TIME via a buffered channel. This prevents race conditions on state updates but requires care to avoid blocking the queue.
- **The Golden Rule**: 
    - ✅ `reduce { ... }` and `postSideEffect(...)` are fast and safe inside `execute { }`.
    - ❌ **NEVER** perform long-running tasks (network, DB, `collect`) directly inside `execute { }`.
    - ✅ **ALWAYS** use `launchEffect { ... }` for asynchronous or blocking operations to keep the intent queue flowing.

## Observability & Global Logging (MviObserver) 🌍
Every transition in the MVI system is tracked by a global observer (inspired by Flutter's BLoC Observer).

- **Automated Lifecycle Logs**: Logs when a ViewModel is created and cleared (useful for leak detection).
- **Intent Tracking**: Logs every user action (Intent) sent to the ViewModel.
- **State Delta Tracking**: Logs the `prev` and `next` state types during every reduction.
- **SideEffect Dispatch**: Tracks transient events like navigation or notifications.

**Advanced Insight:** This system allows for **Time-Travel Debugging**. By reviewing the sequential logs, developers can reconstruct the exact user journey leading to a specific state or error.

### Example: Proper Async Pattern
```kotlin
fun login() = execute {
    // 1. Fast atomic check and loading state update
    var shouldProceed = false
    reduce {
        if (!isLoading) {
            shouldProceed = true
            copy(isLoading = true)
        } else this
    }
    
    if (!shouldProceed) return@execute

    // 2. Offload slow work to a separate coroutine via launchEffect
    launchEffect {
        repository.login(request).collect { result ->
            result.onSuccess { 
                execute { reduce { copy(isLoading = false, user = it) } }
            }
            result.onError { 
                execute { reduce { copy(isLoading = false, error = it) } }
            }
        }
    }
}
```

---
*Key implementation: `BaseMviViewModel` in `:core:common`.*
