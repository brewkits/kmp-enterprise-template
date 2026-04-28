# KMP Alpha Micro-Frontends Architecture (Research Phase Rating)

## The Core Problem: Circular Dependencies & Build Times

In a large-scale application (Super App), traditional "layered" architecture (UI -> Domain -> Data) often breaks down when scaled across multiple independent teams. 
If the `Chat` module needs to show a User Profile, it depends on the `User` module. If the `User` module needs to send a direct message, it depends on the `Chat` module. This leads to **Circular Dependencies** (which Gradle bans) and **Massive Recompilations** (changing one module triggers a rebuild of the entire app).

## The Solution: Strict API / Implementation Split (Micro-Frontends)

We adopt the **`api` vs `impl` modularization pattern**. Every major feature is split into two Gradle modules:

1. **`:feature:[name]:api`**: Contains ONLY pure Kotlin Interfaces, `@Serializable` Routing objects, and minimal Data Classes (Domain Models). **Zero dependencies on Compose, Ktor, Room, etc.**
2. **`:feature:[name]:impl`**: Contains the actual UI (Compose), ViewModels, Repositories, Ktor API calls, and DB logic. This module implements the `api` module.

### How it Works (The "Magic" of Loose Coupling)

#### 1. Routing Without Knowing the UI
Instead of `Chat` depending on `User:impl` to navigate to a profile screen, `Chat` ONLY depends on `User:api`.

```kotlin
// In :feature:user:api
interface UserFeatureApi {
    @Serializable
    data class ProfileRoute(val userId: String)
}

// In :feature:chat:impl (Depends on :feature:user:api)
fun onAvatarClicked(userId: String) {
    navigator.navigateTo(UserFeatureApi.ProfileRoute(userId))
}
```

Notice how `Chat` doesn't know *how* `ProfileRoute` is rendered, or what ViewModel it uses. It just sends a route.

#### 2. Koin (Dependency Injection) as the "Glue"
The ONLY module that depends on ALL `:impl` modules is `:composeApp` (the "App Shell" or "Composition Root").
During app startup, `:composeApp` collects Koin Modules from all `impl` modules and wires them together.

```kotlin
// In :composeApp
val appModule = module {
    // composeApp knows about implementations and registers them to interfaces
    single<UserFeatureApi> { UserFeatureImpl() }
}
```

#### 3. Cross-Module Data Sharing
If `Settings` needs to display the current User's name, it doesn't query the Database directly. It observes a Flow from the `api`:

```kotlin
// In :feature:settings:impl (Depends on :feature:user:api)
class SettingsViewModel(private val userApi: UserFeatureApi) : ViewModel() {
    val currentUserName = userApi.observeCurrentUser().map { it?.name ?: "Guest" }
}
```

## Why This is a Research Phase Architecture

1. **Lightning Fast Builds (Incremental Compilation)**: If Team A changes a complex UI animation in `:feature:user:impl`, Team B working on `:feature:chat` **does not recompile**. Team B only depends on `:feature:user:api`, which hasn't changed.
2. **True Independent Teams**: A team can develop and test an `:impl` module completely in isolation, using a "dummy" app shell.
3. **No Circular Dependencies**: `Chat:impl` depends on `User:api`. `User:impl` depends on `Chat:api`. The `impl` modules never depend on each other.
4. **Mocking & Testing**: Writing Unit Tests is effortless because you can simply Mock the `UserFeatureApi` interface instead of complex Repositories or UI components.

## Action Plan for Your Project

You have already structured your project with `:feature:user:api` and `:feature:user:impl`. 
To reach Research Phase across the entire app:
1. Extract `LoginFeatureApi`, `ChatFeatureApi`, `SettingsFeatureApi` into separate modules.
2. Ensure ALL inter-module navigation uses the Type-Safe `@Serializable` objects from the `api` modules.
3. Ensure no `:impl` module depends on another `:impl` module in `build.gradle.kts`.

---
*Architected and Audited by Senior KMP Tech Lead - April Research Phase*
