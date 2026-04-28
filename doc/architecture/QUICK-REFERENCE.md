# ⚡ KMP Quick Reference Research Phase

> **Purpose**: Fast decision-making reference for architects and tech leads.
> **Usage**: Print/bookmark for quick lookup during system design.

---

## 1. Decision Matrix: Choosing the Right Interop

| Scenario | Recommended Approach | Why? | Example Libraries |
|----------|----------------------|------|-------------------|
| **iOS System API** | CInterop (.def) | Native performance, full access | CoreLocation, Security |
| **Pure Swift Lib** | Adapter + DI | CInterop doesn't support Pure Swift | CryptoSwift, Kingfisher |
| **Android SDK API** | Interface + DI | Platform-specific implementation | GPS, Sensors, Bluetooth |
| **Simple Utility** | Expect/Actual | Lowest overhead, easy to read | UUID, Logger, Date |
| **Cross-platform UI** | Compose Multiplatform | Shared UI with native perf | Material 3 Components |

---

## 2. Kotlin ↔ Swift Type Mapping (Research Phase)

| Kotlin Type | Swift Type (Swift Export) | Note |
|-------------|----------------------------|------|
| `String` | `String` | Direct bridge |
| `Int / Long` | `Int32 / Int64` | Native primitives |
| `data class` | `struct` | Direct mapping |
| `suspend fun` | `async throws` | Natural concurrency |
| `Flow<T>` | `AsyncSequence<T>` | Reactive streams (via SKIE) |
| `sealed class` | `enum` | Exhaustive pattern matching |

---

## 3. Architecture Layers

1. **Presentation Layer**: Native UI (SwiftUI / Compose) + Shared ViewModel.
2. **Domain Layer**: Shared Use Cases + Entities.
3. **Data Layer**: Shared Repositories + Room KMP / Ktor.
4. **Interop Layer**: Swift Export + SKIE + Koin.

---

## 4. Stability Status (April Research Phase)

- **Kotlin 2.3.x**: Stable
- **Swift Export**: Stable
- **Compose iOS**: Stable
- **Room KMP**: Stable
- **Context Parameters**: Stable
