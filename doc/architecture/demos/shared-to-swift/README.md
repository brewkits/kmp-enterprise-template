# Demo: Shared → Swift (CInterop & Adapter Pattern)

## ❓ WHY - Why do we need Shared → Swift?

### 🔴 Real-world Problem
You are building a KMP app with shared business logic. The app needs:
- ✅ **Location access** using the system GPS API (iOS has CoreLocation, Android has LocationManager)
- ✅ **Data encryption** using a crypto library (iOS has CryptoSwift, Android has Java Crypto)

**BUT:**
- Kotlin `commonMain` cannot call `CoreLocation` directly (it's an iOS SDK)
- Kotlin `commonMain` cannot call `CryptoSwift` directly (it's a Pure Swift library)

**🤔 So how does shared code access platform APIs?**

### ✅ Solution
1. **CInterop**: For calling system Objective-C/C frameworks (CoreLocation, Foundation, UIKit).
2. **Adapter Pattern**: For calling Pure Swift libraries (CryptoSwift, Kingfisher).

### 🎯 What does this demo solve?

| Problem | Solution in Demo | File |
|---------|-------------------|------|
| Accessing iOS-only System API | Using CInterop to call `CoreLocation` | `SharedModule.kt` |
| Accessing Pure Swift Library | Adapter Pattern + Dependency Injection | `SharedModule.kt` |
| Handling Async results | Suspend functions + iOS Callbacks | `SharedModule.kt` |
| Memory Management | `memScoped` and pointers handling | `SharedModule.kt` |
| Need logs for debugging | Logging at every step | Both files |

## 📁 Demo Files

### ✅ Files included:
- `SharedModule.kt`: Kotlin code (iosMain) showing interop.
- `SwiftUsageDemo.swift`: Swift code showing how to use the above and provide the Adapter.
- `NativeAPIsDemo.kt`: Direct calls to `UIDevice` and `NSUserDefaults`.

## 📋 Detailed Description
This demo illustrates how the Shared Module (Kotlin) calls native iOS APIs through CInterop:
- ✅ Handling iOS delegates and callbacks.
- ✅ Safe memory management.
- ✅ **Detailed logging at every step to understand the flow.**

## 🎯 Objectives
1. ✅ Understand **WHY** we need CInterop and the Adapter pattern.
2. ✅ How to call Objective-C frameworks from Kotlin.
3. ✅ How to call Pure Swift libraries from Kotlin using Interfaces.
4. ✅ Safe use of `memScoped` and pointers.
5. ✅ Bridge between iOS delegates and Kotlin lambdas.
