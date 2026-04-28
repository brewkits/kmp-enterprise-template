# Architecture (Updated Research Phase-03-26)

Technical architecture documentation for KMP Base project.

## Module Structure

### Core Modules (Pure Infrastructure Layer)
Core modules are **Pure Generic**. They contain no business logic and can be copied to any other project.

```
core/
├── common/      # Shared infrastructure models (DataResult, PaginatedResponse, BaseRepository)
├── logger/      # Logging system (AppLogger, FlowLogger, Tree pattern)
├── network/     # HTTP client (NetworkClient, Environment, BaseRemoteDataSource)
├── storage/     # Secure storage (SecureStorage interface, KVault implementation)
├── database/    # Room database centralized module
├── error/       # Error handling (ApiError, ErrorNormalizer interface)
└── ui/          # Common UI components and base classes
```

### Feature Modules (Domain & Feature Data)
Features are isolated by domain. They contain their own models, repositories, and local/remote data sources.

```
feature/
├── login/       # Login flow, authentication logic
├── chat/        # Messaging, conversations, ChatApiConstants
├── user/        # Profile management, AppDatabase (Room), User domain
└── settings/    # App settings, theme/language management
```

### Application Layer (composeApp)
The glue that binds everything together. It handles DI configuration and the main UI entry point.

```
composeApp/
├── data/
│   ├── error/       # App-specific error mapping (AppErrorNormalizer)
│   ├── remote/      # App-specific API constants (ApiConstant.kt)
│   └── local/       # App-specific storage keys (StorageKeys.kt)
├── di/              # Koin DI orchestrator (AppModule.kt)
└── ui/              # Main navigation and app-wide UI
```

## Key Architectural Decisions

### 1. Interface Injection over Expect/Actual
We moved away from `expect/actual` for complex logic like Database builders or Build configurations.

**Pattern:**
- Define `interface RoomDatabaseFactory` in `commonMain`.
- Implement `AndroidRoomDatabaseFactory` and `IosRoomDatabaseFactory` in platform source sets.
- Inject the implementation using **Koin**.

**Benefit:**
- **Testability:** We can inject an `InMemoryRoomDatabaseFactory` in JVM unit tests.
- **Decoupling:** `commonMain` doesn't need to know about `Context` (Android) or `NSHomeDirectory` (iOS).

### 2. Feature-First Modularization
The project is split into features to reduce build times and ensure clear boundaries.
- `feature:chat` depends on `feature:user` (to get sender info).
- Features depend on `core:*` modules for infrastructure.
- Circular dependencies are strictly forbidden.

### 3. Removal of `:core:data`
The `:core:data` module was removed as it became a "God Module" containing mixed domain logic.
- Generic infrastructure moved to `core:common`.
- App-specific constants moved to `composeApp`.
- Domain-specific Room entities moved to `feature:user`.

## Dependency Graph

```
composeApp
  ├─> feature:login ─> feature:user, core:common, core:ui
  ├─> feature:chat  ─> feature:user, core:common, core:ui
  ├─> feature:user  ─> core:common, core:storage, core:network
  └─> core:common   ─> core:network, core:error, core:logger
```

## Layer Separation

```
┌─────────────────────────────────────────┐
│  Presentation (composeApp / features)   │  UI, ViewModels (Orbit MVI)
├─────────────────────────────────────────┤
│  Domain (feature modules)               │  Repositories, Domain Models
├─────────────────────────────────────────┤
│  Data (feature modules)                 │  DAOs, RemoteDataSources
├─────────────────────────────────────────┤
│  Infrastructure (core modules)          │  Generic Network, Storage, Logger
└─────────────────────────────────────────┘
```

## Data Flow (MVI with Orbit)

```
UI (Compose) ─> Intent ─> ViewModel (Orbit Container)
                               ↓
Repository (Flow<DataResult<T>>) ─> Remote/Local Data
                               ↓
ViewModel ─> State/SideEffect ─> UI
```

---
**Status:** ✅ Refactored & Optimized
**Target Platforms:** Android (min 24), iOS (min 15)
**Tooling:** Kotlin 2.2.10, AGP 8.9.1, Compose Multiplatform 1.10.3
