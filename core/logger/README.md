# Core Logger Module

## Overview
A cross-platform logging engine inspired by Timber, designed for security and flexibility. It supports pluggable "Trees" to handle logs differently based on the environment (Debug vs. Production).

## Key Features

### 1. Pluggable Tree Architecture
You can plant different `LogTree` implementations at runtime:
- **DebugTree**: Logs to platform console (Logcat on Android, NSLog on iOS). Requires a `BuildConfiguration` to gate output.
- **PiiRedactingTree**: 🛡️ **Security Essential**. Redacts emails, JWTs, and passwords from logs. Automatically drops DEBUG/INFO logs in release builds.
- **CrashlyticsTree**: Simulates sending error logs to remote monitoring services.
- **FilteredTree**: Filters logs by level or tag.

### 2. FlowLogger (Intent Tracking)
A specialized logger to capture the "Flight Recorder" data of your app:
- **UI Events**: `FlowLogger.uiInput("LoginButtonClicked")`
- **Network Events**: `FlowLogger.networkInput("GET /v1/user")`
- **Logic Events**: `FlowLogger.logicInput("Processing payment")`
- **Performance**: Zero-overhead when disabled in production.

### 3. Native Platform Bridges
Uses `expect/actual` to call native platform logging APIs, ensuring that logs appear correctly in IDE consoles (Android Studio Logcat / Xcode Console).

## Usage

### Planting Trees (Initialization)
Plant trees during app startup (e.g., in `initKoin`):

```kotlin
val config: BuildConfiguration = get()

if (config.isDebug) {
    // 1. Console logging for developers
    AppLogger.plant(DebugTree(config))
    FlowLogger.isEnabled = true
}

// 2. Secure logging for production (PII masked)
val crashTree = CrashlyticsTree()
AppLogger.plant(PiiRedactingTree(delegate = crashTree, isDebug = config.isDebug))
```

### Logging Messages
```kotlin
AppLogger.d("TAG", "Debug message")
AppLogger.e("TAG", "Error occurred", exception)
```

## Performance
The logger uses `kotlinx-atomicfu` for lock-free tree management and bounded memory for `FlowLogger` (max 500 entries), ensuring no memory leaks or UI jank.
