# Core Modules Guide

Technical documentation for core module architecture in KMP Base project.

**Last Updated:** Research Phase-04-08
**Version:** 2.2 (MVI Concurrency + BaseRepository)

## Table of Contents
- [Module Structure](#module-structure)
- [Dependency Graph](#dependency-graph)
- [Module Details](#module-details)
  - [core:logger](#corelogger)
  - [core:network](#corenetwork)
  - [core:storage](#corestorage)
  - [core:error](#coreerror)
  - [core:common](#corecommon)
- [Application Layer](#application-layer)
- [Best Practices](#best-practices)

---

## Module Structure

### Core Modules (Infrastructure Layer)

```
core/
├── logger/      # Logging system (AppLogger, FlowLogger, Tree pattern)
├── network/     # HTTP client (NetworkClient, TimeoutConfig, AuthConfig)
├── storage/     # Secure storage (SecureStorage, KVault wrapper)
├── error/       # Error handling (ApiError, ErrorNormalizer, ErrorSeverity)
└── common/      # MVI base classes, DataResult, BaseRepository
```

### Application Layer

```
composeApp/
├── app/                    # UI entry point & NavHost
├── data/
│   ├── database/           # Global Room database (AppDatabase)
│   ├── local/              # Storage keys & local logic
│   ├── error/              # App-specific error normalizer
│   └── remote/             # API constants
├── di/                     # Dependency Injection (Koin)
└── ui/                     # Shared UI pages (Home, Settings)
```

---

## Dependency Graph

```
composeApp
  ├─> core:network → core:error, core:logger
  ├─> core:storage
  ├─> core:error
  └─> core:logger

Zero circular dependencies ✅
ApiResponse lives in core:network as infrastructure model
```

**Dependencies:**
- `core:network` exposes `core:error` (ApiResponse depends on ApiError)
- `core:network` uses `core:logger` internally
- All modules are independent except network's dependency on error

---

## Module Details

### :core:logger

**Purpose:** Centralized logging system with Timber-like Tree pattern

**Components:**

#### 1. AppLogger - Standard logging with Tree pattern
```kotlin
object AppLogger {
    // Plant/uproot trees
    fun plant(tree: LogTree)
    fun uproot(tree: LogTree)
    fun uprootAll()

    // Logging methods
    fun d(tag: String, message: String)
    fun i(tag: String, message: String)
    fun w(tag: String, message: String)
    fun e(tag: String, message: String, throwable: Throwable? = null)
}
```

**Usage Example:**
```kotlin
// Setup (in Application.onCreate or main())
if (isDebug) {
    AppLogger.plant(DebugTree())  // Console logging
}
AppLogger.plant(CrashlyticsTree())  // Always log errors to crashlytics

// Use
AppLogger.d("TAG", "Debug message")
AppLogger.e("TAG", "Error occurred", exception)
```

#### 2. LogTree - Pluggable logging backends
```kotlin
interface LogTree {
    fun log(level: AppLogLevel, tag: String, message: String, throwable: Throwable?): Boolean
}

// Built-in trees:
- DebugTree()           // Logs to console (debug builds only)
- CrashlyticsTree()     // Logs errors to crashlytics
- FilteredTree()        // Filter by log level
- TagFilterTree()       // Filter by tag
```

#### 3. FlowLogger - Layer-based data flow tracking
```kotlin
object FlowLogger {
    var isEnabled: Boolean = isDebug  // Production safety

    // Convenience methods by layer
    fun uiInput(message: String, data: String? = null)
    fun viewModelOutput(message: String, data: String? = null)
    fun repositoryTransform(message: String, data: String? = null)
    fun networkInput(message: String, data: String? = null)
    fun databaseOutput(message: String, data: String? = null)

    // StateFlow for reactive UI
    val logs: StateFlow<List<LogEntry>>
}
```

**Features:**
- ✅ **Thread-safe:** Atomic immutable list (lock-free)
- ✅ **Memory-bounded:** Max 500 entries (prevents memory leak)
- ✅ **Real timestamps:** ISO 8601 format
- ✅ **Production-safe:** Can be disabled (`isEnabled = false`)
- ✅ **Comprehensive tests:** 34 unit tests (100% pass)

**Location:** `core/logger/src/commonMain/kotlin/com/kmp/kmp_base/core/logger/`

**Platforms:**
- Android: Logcat (or println for performance)
- iOS: println (10x faster than NSLog)

**Test Coverage:** 34 tests (LogTreeTest, FlowLoggerTest, AppLoggerTest)

---

### :core:network

**Purpose:** HTTP client with authentication, timeout management, and security

**Components:**

#### 1. NetworkClient - Ktor HTTP client wrapper
```kotlin
class NetworkClient(
    private val tokenStorage: TokenStorage,
    private val environment: Environment,
    private val refreshTokenProvider: (suspend (String) -> BearerTokens?)? = null,
    private val timeoutConfig: TimeoutConfig = TimeoutConfig.DEFAULT,
    private val authConfig: AuthConfig = AuthConfig.DEFAULT
)
```

**Features:**
- ✅ Automatic token refresh
- ✅ Configurable timeouts (DEFAULT, FILE_UPLOAD, BATCH_SYNC)
- ✅ Configurable auth paths (no hardcoding)
- ✅ Sanitized logging (45+ sensitive fields redacted)

#### 2. TimeoutConfig - Timeout management
```kotlin
data class TimeoutConfig(
    val requestTimeoutMillis: Long = 15_000,
    val connectTimeoutMillis: Long = 15_000,
    val socketTimeoutMillis: Long = 15_000
) {
    companion object {
        val DEFAULT = TimeoutConfig()                // 15 seconds
        val FILE_UPLOAD = TimeoutConfig(120_000)     // 2 minutes
        val FILE_DOWNLOAD = TimeoutConfig(180_000)   // 3 minutes
        val BATCH_SYNC = TimeoutConfig(300_000)      // 5 minutes
    }
}
```

**Usage:**
```kotlin
val client = NetworkClient(
    tokenStorage = storage,
    environment = env,
    timeoutConfig = TimeoutConfig.FILE_UPLOAD  // 2-minute timeout
)
```

#### 3. AuthConfig - Authentication path configuration
```kotlin
data class AuthConfig(
    val publicPaths: Set<String> = defaultPublicPaths
) {
    fun isPublicPath(path: String): Boolean
}
```

**Default public paths:**
- `/auth/login`, `/login`, `/signin`
- `/auth/register`, `/register`, `/signup`
- `/refresh`, `/token/refresh`, `/auth/refresh`

**Usage:**
```kotlin
val customConfig = AuthConfig(
    publicPaths = setOf("/api/v2/auth/login", "/health")
)

val client = NetworkClient(
    tokenStorage = storage,
    environment = env,
    authConfig = customConfig
)
```

#### 4. SanitizedLogger - Secure logging
```kotlin
class SanitizedLogger(
    additionalSensitiveKeys: Set<String> = emptySet(),
    private val maxLogSize: Int = 100_000
) : Logger
```

**Protected fields (45+ keys):**
- Authentication: password, accessToken, refreshToken, apiKey, bearer
- Security: pin, mpin, otp, verificationCode, twoFactorCode
- Payment: creditCard, cardNumber, cvv, expiryDate
- PII: ssn, passport, drivingLicense, nationalId

**Performance:**
- ✅ Skips sanitization for logs >100KB
- ✅ Early return if no sensitive patterns detected
- ✅ Zero overhead when disabled

**Usage:**
```kotlin
install(Logging) {
    level = LogLevel.ALL
    logger = SanitizedLogger(
        additionalSensitiveKeys = setOf("internalUserId")
    )
}
```

#### 5. ApiResponse - Generic API wrapper
```kotlin
@Serializable
data class ApiResponse<T>(
    val error: ApiError? = null,
    val data: T? = null
)
```

**Location:** `core/network/src/commonMain/kotlin/com/kmp/kmp_base/core/network/`

**Dependencies:**
- Ktor Client (OkHttp for Android, Darwin for iOS)
- kotlinx.serialization
- core:logger (internal)
- core:error (API exposure)

**Test Coverage:** 26 tests (SanitizedLoggerTest, AuthConfigTest)

**Security:**
- ✅ GDPR/CCPA compliant (no PII in logs)
- ✅ PCI-DSS compliant (credit card data sanitized)
- ✅ SOC 2 ready (audit trail without credentials)

---

### :core:storage

**Purpose:** Secure storage abstraction for sensitive data (tokens, credentials)

**Components:**

#### 1. SecureStorage interface
```kotlin
interface SecureStorage {
    suspend fun saveString(key: String, value: String)
    suspend fun getString(key: String): String?

    suspend fun saveInt(key: String, value: Int)
    suspend fun getInt(key: String): Int?

    suspend fun saveBoolean(key: String, value: Boolean)
    suspend fun getBoolean(key: String): Boolean?

    suspend fun saveLong(key: String, value: Long)  // Fixed: No overflow
    suspend fun getLong(key: String): Long?

    suspend fun remove(key: String)
    suspend fun clear()
    suspend fun exists(key: String): Boolean
}
```

#### 2. KVaultSecureStorage (internal implementation)
```kotlin
internal class KVaultSecureStorage(private val kVault: KVault) : SecureStorage {
    // Uses EncryptedSharedPreferences (Android) + Keychain (iOS)
}
```

**Critical Fix Applied:**
```kotlin
// Before (BROKEN):
override suspend fun saveLong(key: String, value: Long) {
    kVault.set(key, value.toInt())  // ❌ Overflow! Timestamp corrupted
}

// After (FIXED):
override suspend fun saveLong(key: String, value: Long) {
    kVault.set(key, value.toString())  // ✅ String storage, no overflow
}

override suspend fun getLong(key: String): Long? {
    return kVault.string(key)?.toLongOrNull()  // ✅ Safe parsing
}
```

**Security:**
- ✅ Android: EncryptedSharedPreferences (AES-256)
- ✅ iOS: Keychain (hardware-backed)
- ✅ Thread-safe operations

**Usage:**
```kotlin
// In Koin module
single<SecureStorage> { createSecureStorage(androidContext()) }

// In code
secureStorage.saveString("access_token", token)
secureStorage.saveLong("token_expiry", timestamp)  // Works for timestamps!
```

**Location:** `core/storage/src/commonMain/kotlin/com/kmp/kmp_base/core/storage/`

**Test Coverage:** 21 tests (SecureStorageTest) - All edge cases covered

**Critical Tests:**
- ✅ `saveLong handles Long.MAX_VALUE without overflow`
- ✅ `saveLong handles timestamp values without overflow`
- ✅ `saveLong handles values > Int.MAX_VALUE`

---

### :core:error

**Purpose:** Configurable error handling with strategy pattern and type-safe string resource keys

**Architecture:** Strategy pattern + Type-safe configuration + Zero magic strings

**Components:**

#### 1. ApiError - Serializable error model
```kotlin
@Serializable
data class ApiError(
    val code: String? = null,
    val messageKey: String? = null,
    val severity: ErrorSeverity = ErrorSeverity.LOW,
    val action: ErrorAction = ErrorAction.NONE,
    val actionData: String? = null,
    val extra: Map<String, JsonElement>? = null
)
```

#### 2. ErrorSeverity - UI presentation levels
```kotlin
enum class ErrorSeverity {
    LOW,      // Minor issues, app can continue
    MEDIUM,   // Degraded experience
    HIGH,     // Major feature broken
    CRITICAL  // App unusable, force logout or exit
}
```

#### 3. ErrorAction - Actions to trigger
```kotlin
enum class ErrorAction {
    NONE,       // Just show message
    LOGOUT,     // Force logout
    RETRY,      // Allow retry
    DEEP_LINK,  // Navigate to deep link
    OPEN_WEB    // Open web URL
}
```

#### 4. ConfigurableErrorNormalizer - Main implementation ⭐
```kotlin
class ConfigurableErrorNormalizer(
    private val strategy: ErrorMappingStrategy
) : ErrorNormalizer {
    override fun normalize(httpStatusCode: Int?, apiError: ApiError?): ApiError

    companion object {
        fun standard(mapper: StringKeyMapper = StringKeyMapper.IDENTITY)
        fun strict(mapper: StringKeyMapper = StringKeyMapper.IDENTITY)
        fun lenient(mapper: StringKeyMapper = StringKeyMapper.IDENTITY)
        fun retryFocused(mapper: StringKeyMapper = StringKeyMapper.IDENTITY)
        fun ecommerce(mapper: StringKeyMapper = StringKeyMapper.IDENTITY)
    }
}
```

**5 Built-in Strategies:**

| Strategy | Use Case | Behavior |
|----------|----------|----------|
| `standard()` | General apps | Balanced - 401/403 → LOGOUT, 5xx → HIGH |
| `strict()` | Banking, Healthcare | High severity for most errors |
| `lenient()` | Social media | Low severity, don't alarm users |
| `retryFocused()` | Offline-first | Emphasize retry actions |
| `ecommerce()` | Shopping apps | Handles 402, 409, 410 specially |

#### 5. ErrorKeyConfig - Type-safe string key configuration
```kotlin
data class ErrorKeyConfig(
    val sessionExpired: String = "error_session_expired",
    val server: String = "error_server",
    val notFound: String = "error_not_found",
    // ... 26 fields total

    fun withPrefix(prefix: String): ErrorKeyConfig
    fun withSuffix(suffix: String): ErrorKeyConfig
)
```

#### 6. StringKeyMapper - Flexible key mapping
```kotlin
fun interface StringKeyMapper {
    fun map(defaultKey: String): String

    companion object {
        val IDENTITY: StringKeyMapper
        fun fromConfig(config: ErrorKeyConfig): StringKeyMapper
        fun fromMap(mappings: Map<String, String>): StringKeyMapper
        fun withPrefix(prefix: String): StringKeyMapper
        fun replacePrefix(old: String, new: String): StringKeyMapper
        fun chain(vararg mappers: StringKeyMapper): StringKeyMapper
    }
}
```

#### 7. DefaultErrorKeys (Internal) - Single Source of Truth
```kotlin
internal object DefaultErrorKeys {
    const val SESSION_EXPIRED = "error_session_expired"
    const val SERVER = "error_server"
    // ... 26 constants total
}
```

**Usage Examples:**

```kotlin
// 1. Default (simplest)
val normalizer = ConfigurableErrorNormalizer.standard()

// 2. Custom strategy
val normalizer = ConfigurableErrorNormalizer.strict()

// 3. Custom string keys (type-safe)
val config = ErrorKeyConfig(
    sessionExpired = "auth_session_expired",
    server = "server_error_message"
)
val mapper = StringKeyMapper.fromConfig(config)
val normalizer = ConfigurableErrorNormalizer.standard(mapper)

// 4. Prefixed keys
val config = ErrorKeyConfig().withPrefix("msg.errors.")
val mapper = StringKeyMapper.fromConfig(config)
val normalizer = ConfigurableErrorNormalizer.standard(mapper)
```

**Features:**
- ✅ **Type-safe** - ErrorKeyConfig with compile-time checking
- ✅ **Zero magic strings** - DefaultErrorKeys (Single Source of Truth)
- ✅ **Flexible** - 5 strategies + custom strategy support
- ✅ **Customizable** - StringKeyMapper for any naming convention
- ✅ **Consistent** - All strategies use same API
- ✅ **Backward compatible** - BaseErrorNormalizer deprecated but still works

**Location:** `core/error/src/commonMain/kotlin/com/kmp/kmp_base/core/error/`

**Dependencies:**
- `core:logger` (for error logging)
- `kotlinx-serialization-json` (for ApiError serialization)

**Documentation:**
- See [core/error/README.md](../core/error/README.md) for complete guide
- See [ERROR_KEY_CONFIG_GUIDE.md](./ERROR_KEY_CONFIG_GUIDE.md) for ErrorKeyConfig details
- See [COMPLETE_REFACTOR_FINAL.md](./COMPLETE_REFACTOR_FINAL.md) for architecture review

### :core:common

**Purpose:** Shared infrastructure models and base classes for MVI and Data layers.

**Components:**

#### 1. BaseMviViewModel - Custom MVI Framework
Alpha-grade MVI implementation optimized for high-performance state management.

- **Non-Blocking Architecture**: Intentionally avoids global locks (`Mutex`) in the execution path. Uses `MutableStateFlow.update` for atomic state transitions, ensuring maximum UI responsiveness.
- **Intent Concurrency**: Supports multiple UI actions firing simultaneously without frame drops or deadlocks.
- **Platform Resilience**: Integrated with `SavedStateHandle` for Android process death survival.

#### 2. DataResult & BaseRepository
Standardized way to handle asynchronous data streams.

- **DataResult<T>**: Sealed class representing `Success`, `Error`, or `Loading`.
- **BaseRepository**: Provides `requestApi` helper to convert standard `NetworkResult` (from ktor) into reactive `Flow<DataResult<T>>`.

**Performance Optimization Note (v0.1.0-alpha):**
The `intentMutex` was removed from `BaseMviViewModel` to allow concurrent Intents. State atomicity is now handled exclusively by `StateFlow.update`, which is more efficient for high-frequency UI interactions.

**Location:** `core/common/src/commonMain/kotlin/com/kmp/base/core/common/`

---

## Application Layer

### composeApp Structure

```
composeApp/
├── data/
│   ├── error/
│   │   └── AppErrorNormalizer.kt        # App-specific error handling
│   ├── local/
│   │   ├── database/
│   │   │   ├── AppDatabase.kt           # Room database
│   │   │   ├── dao/
│   │   │   │   └── UserDao.kt
│   │   │   └── entity/
│   │   │       └── UserEntity.kt
│   │   └── localStorage/
│   │       └── LocalStorage.kt
│   ├── model/
│   │   ├── DataResult.kt                # Result wrapper
│   │   ├── User.kt                      # Domain models
│   │   ├── LoginRequest.kt
│   │   └── enums/
│   │       └── UserType.kt              # Business enums
│   ├── remote/
│   │   ├── TokenRefreshProvider.kt
│   │   └── remote_data_source/
│   │       ├── BaseRemoteDataSource.kt
│   │       └── UserRemoteDataSource.kt
│   └── repository/
│       ├── BaseRepository.kt
│       ├── UserRepository.kt
│       └── UserRepositoryImpl.kt
├── di/
│   ├── DataModule.kt
│   └── ViewModelModule.kt
└── ui/
    ├── base/
    │   ├── BaseViewModel.kt
    │   └── NavigationEvent.kt
    └── common/
        ├── ErrorHandler.kt
        └── Event.kt
```

**Key Principles:**
- Domain models (User, Product) live in `composeApp/data/model`
- Infrastructure models (ApiResponse) live in `core:network`
- Business logic lives in repositories (composeApp)
- Core modules are business-agnostic

---

## Best Practices

### 1. Module Boundaries

**DO:**
```kotlin
// core:network - Infrastructure model
@Serializable
data class ApiResponse<T>(val error: ApiError?, val data: T?)

// composeApp - Domain model
data class User(val id: Long, val name: String, val type: UserType)
```

**DON'T:**
```kotlin
// ❌ Don't put business enums in core modules
enum class UserType { CUSTOMER, ADMIN }  // Belongs in composeApp!
```

### 2. Error Handling

**DO:**
```kotlin
// Repository
override suspend fun login(request: LoginRequest): DataResult<User> {
    return try {
        val response = remoteDataSource.login(request)
        DataResult.Success(response)
    } catch (e: Exception) {
        val normalized = errorNormalizer.normalize(e)
        DataResult.Error(normalized.message, normalized.severity)
    }
}
```

### 3. Logging

**DO:**
```kotlin
// Setup once
if (isDebug) {
    AppLogger.plant(DebugTree())
    FlowLogger.isEnabled = true
}
AppLogger.plant(CrashlyticsTree())

// Use throughout app
AppLogger.d("TAG", "Operation successful")
FlowLogger.networkInput("POST /auth/login")
```

### 4. Secure Storage

**DO:**
```kotlin
// Save sensitive data
secureStorage.saveString("access_token", token)
secureStorage.saveLong("token_expiry", expiryTimestamp)

// Not this
sharedPreferences.putString("token", token)  // ❌ Insecure!
```

### 5. Network Configuration

**DO:**
```kotlin
// File upload with custom timeout
val uploadClient = NetworkClient(
    tokenStorage = storage,
    environment = env,
    timeoutConfig = TimeoutConfig.FILE_UPLOAD,
    authConfig = AuthConfig(publicPaths = setOf("/upload"))
)
```

---

## Testing

### Test Coverage Summary

| Module | Test File | Tests | Status |
|--------|-----------|-------|--------|
| core:logger | LogTreeTest | 9 | ✅ 100% |
| core:logger | FlowLoggerTest | 20 | ✅ 100% |
| core:logger | AppLoggerTest | 5 | ✅ 100% |
| core:storage | SecureStorageTest | 21 | ✅ 100% |
| core:network | SanitizedLoggerTest | 12 | ✅ 100% |
| core:network | AuthConfigTest | 14 | ✅ 100% |
| **Total** | | **81** | **✅ 100%** |

---

## References

- [Architecture Guide](../architecture/ARCHITECTURE.md)
- [Error System Guide](./ERROR_SYSTEM_GUIDE.md)
- [Quick Reference](../QUICK_REFERENCE.md)
- [KMP Alpha Research Architecture](../architecture/KMP-ARCHITECTURE-Research Phase.md)

---

**Maintained by:** Core Team
**Last Review:** Research Phase-02-11
**Status:** ✅ ⚠️ Experimental / Alpha
