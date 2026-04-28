# Demo: Swift → Shared (Modern Interop)

## 📋 Description
This demo illustrates how Swift (iOS) calls into the Shared Module using modern Research Phase patterns:
- Synchronous function calls.
- Asynchronous calls with `async/await` (bridged from `suspend` functions).
- Reactive data streams (bridged from `StateFlow` to `AsyncSequence` via SKIE).
- Handling `sealed classes` as Swift `enums`.

## 🎯 Objectives
1. Understand how Swift Export transforms Kotlin code.
2. Use `async/await` to call `suspend` functions.
3. Observe `StateFlow` from SwiftUI.
4. Exhaustive pattern matching with Swift `enums`.
5. Automatic type mapping (String, Int, Data classes).

## 📁 Demo Files
- `SwiftToSharedDemo.swift`: SwiftUI code calling shared logic.

## 🔍 Key Points
### 1. Data Mapping
Kotlin `data class` is automatically mapped to a Swift `struct` or `class` depending on configuration.

### 2. Async/Await
Kotlin `suspend fun` becomes `async throws` in Swift.

## 🚀 Running the Demo
### Requirements
- Kotlin 2.2.0+
- SKIE plugin enabled
- Swift Export enabled
