# Demo: Shared → Android (Platform Abstraction)

## 📋 Description
This demo illustrates how the Shared Module (Kotlin) calls Android platform APIs using:
1. **Expect/Actual**: For simple platform utilities.
2. **Interface + DI**: For complex platform services.

## 🎯 Objectives
1. Use Expect/Actual for simple utilities.
2. Apply Interface + DI for complex services.
3. Access Android system services from shared code.
4. Pass Android `Context` safely.
5. Best practices for clean architecture.

## 📁 Demo Files
- `AndroidPlatformAPIs.kt`: Using `Build` and `Context` APIs.
- `AndroidStorageDemo.kt`: Using `SharedPreferences`.
- `AndroidDISetup.kt`: Koin configuration for Android.

## 🔍 Key Points
### 1. Simple Utilities
Expect/Actual is best for simple, stateless utilities like logging or device info.

### 2. Complex Services
For services that require `Context` or have complex dependencies, use an `interface` in `commonMain` and implement it in `androidMain`.
