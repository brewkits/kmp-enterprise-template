# Architecture (Updated Gold Release 05-2026)

Technical architecture documentation for KMP Base project.

## Module Structure

### Core Modules (Pure Infrastructure Layer)
Core modules are **Pure Generic**. They contain no business logic and can be copied to any other project.

```
core/
├── common/      # Shared infrastructure (DataResult, BaseRepository, GlobalMviObserver)
├── logger/      # Logging system (AppLogger, FlowLogger, Tree pattern)
├── network/     # HTTP client (NetworkClient with LRU Cache, BaseRemoteDataSource)
├── storage/     # Secure storage (SecureStorage interface, KVault implementation)
├── database/    # Room database centralized module (SQLCipher encryption)
├── error/       # Error handling (ApiError, ErrorNormalizer interface)
├── ui/          # Design System & SDUI Engine (SduiRenderer, SduiRegistry)
└── telemetry/   # Industrial monitoring (AppTracer, Leak Canary, FrameProfiler)
```

### Feature Modules (Domain & Feature Data)
Features follow a strict **API/Impl separation** and internal Clean Architecture.

```
feature/[name]/
├── api/         # Public interfaces, shared domain models, navigation routes
└── impl/        # Private implementation (DataSources, Repositories, UseCases, ViewModels)
```

## Key Architectural Decisions

### 1. Unified UseCase Layer (Synergy from Flutter)
Inspired by the Flutter Base, we've introduced a mandatory **UseCase** layer in the Domain section of each feature.
- **Role:** Orchestrates one or more Repositories, performs Domain-level validation, and handles side-effects (e.g., storing tokens after login).
- **Benefit:** ViewModels remain pure UI-logic focused (MVI State/Intent), and Repository implementations stay stateless and reusable.

### 2. Global Observability (MviObserver)
Every `BaseMviViewModel` is automatically hooked into a `GlobalMviObserver`.
- **Functionality:** Tự động tracking Intent execution, State transitions (prev vs next), and Side Effects.
- **Benefit:** Zero-manual logging. Complete traceability of user journeys for debugging and remote monitoring.

### 3. Server-Driven UI (SDUI)
The `:core:ui` module now includes a production-ready **SDUI Engine**.
- **Tech:** Maps JSON component definitions to Compose Multiplatform components via `SduiComponentRegistry`.
- **Capability:** Allows dynamic UI updates for campaigns, landing pages, and complex lists without requiring an App Store update.

### 4. Network Resilience & Cache
- **LRU Cache:** `NetworkClient` manages a cache of `HttpClient` instances (max 10) to optimize memory when calling multiple hosts (S3, CDN, 3P APIs).
- **401 Avalanche Mutex:** Prevents race conditions during token refresh, ensuring only one refresh call is made even if multiple requests fail simultaneously.

## Layer Separation

```
┌─────────────────────────────────────────┐
│  Presentation (features/impl)           │  UI (Compose), ViewModels (MVI)
├─────────────────────────────────────────┤
│  Domain (features/impl)                 │  UseCases, Domain Models
├─────────────────────────────────────────┤
│  Data (features/impl)                   │  Repositories, DAOs, DataSources
├─────────────────────────────────────────┤
│  Infrastructure (core modules)          │  Network, Storage, Logger, SDUI
└─────────────────────────────────────────┘
```

## Data Flow (Industrial MVI)

```
UI (Compose) ─> Intent ─> MviObserver (Log)
                               ↓
Intent Queue ─> UseCase (Logic) ─> Repository (Flow<DataResult<T>>)
                               ↓
ViewModel ─> State/SideEffect ─> UI ─> MviObserver (Log State Change)
```

---
**Status:** ✅ Industrial Ready (v1.0.0-GOLD)
**Target Platforms:** Android (min 26), iOS (min 15)
**Tooling:** Kotlin 2.1.10, AGP 8.7.3, Compose Multiplatform 1.7.3

