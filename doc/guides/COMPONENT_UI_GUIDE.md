# Component-Based UI Guide (Decompose Pattern)

While we use `Navigation-Compose` for app-level routing, we highly encourage adopting the **Child Stack** mindset inspired by **Decompose (Arkadii Ivanov)** for complex screens.

## The Problem
A single `ViewModel` managing a screen with 5 different tabs and 3 dialogs becomes a 1000-line god-object.

## The Solution: Stateful Components
Break down complex screens into smaller `@Composable` functions, each backed by its own localized state holder (or sub-ViewModel) injected via Koin.

```kotlin
@Composable
fun DashboardScreen() {
    // Parent manages layout
    Column {
        HeaderComponent() // Has its own State
        FeedComponent()   // Has its own State & Pagination
    }
}
```
