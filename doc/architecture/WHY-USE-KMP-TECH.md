# ❓ WHY - Why do we need these KMP Technologies?

## 📌 Document Purpose

This document explains **WHY** each technology in the KMP stack must be used, rather than just describing "WHAT" and "HOW".

**Target Audience:** Developers wondering "Why not just stay native? Why do we need KMP?"

---

## 🎯 Overview: Problems KMP Solves

### 🔴 Real-world Problem

Your company needs to develop mobile apps for both iOS and Android.

**Option 1: Pure Native**
```
iOS Team (Swift)              Android Team (Kotlin)
     │                              │
     ├── Business Logic (Swift)     ├── Business Logic (Kotlin)
     ├── Networking (URLSession)    ├── Networking (OkHttp)
     ├── Database (CoreData)        ├── Database (Room)
     └── UI (SwiftUI)               └── UI (Jetpack Compose)

❌ PROBLEMS:
- 2 teams writing the same logic → prone to getting out of sync
- Bugs must be fixed twice
- New features must be implemented twice
- Tests run twice
- Resource costs x2
```

**Option 2: React Native / Flutter**
```
Single Codebase (JavaScript / Dart)
     ├── Business Logic
     ├── Networking
     ├── Database
     └── UI (Custom widgets)

⚠️  PROBLEMS:
- UI is not truly native (performance issues)
- Platform APIs are hard to access
- Complex debugging (bridge overhead)
- Framework lock-in
```

**✅ Option 3: Kotlin Multiplatform (KMP)**
```
                Shared Module (Kotlin)
                      │
        ┌─────────────┴─────────────┐
        │                           │
    iOS Native                Android Native
    (SwiftUI)                 (Jetpack Compose)
        │                           │
        ├── UI (Native)             ├── UI (Native)
        ├── Platform APIs           ├── Platform APIs
        └── Calls Shared            └── Calls Shared

✅ BEST OF BOTH WORLDS:
- Share business logic (60-70% code)
- Keep native UI (100% performance)
- Access platform APIs directly
- No lock-in (can migrate to native any time)
```

---

## 1️⃣ Swift Export - WHY?

### 🔴 Previous Issue (Objective-C Bridge)

**2020-2024:** Kotlin compiled to iOS via Objective-C headers

```swift
// Code an iOS developer had to write:

let viewModel = AuthViewModel()

// ❌ Unnatural - Manual Boxing/Unboxing
let age: KotlinInt? = user.age
let realAge: Int = age?.intValue ?? 0

// ❌ Lost nullability info
let name: String? = user.name as? String

// ❌ Callback hell instead of async/await
viewModel.login(username: "john", password: "pass") { result, error in
    if let result = result {
        // Handle success
    }
}
```

**Issues:**
- 🐢 **Slow**: Boxing/unboxing primitives (Int → NSNumber)
- 😵 **Confusing**: API doesn't look like idiomatic Swift code
- 🪲 **Error-prone**: Type erasure, loss of type information
- 🚫 **No modern features**: No async/await, AsyncSequence

### ✅ Solution: Swift Export (2025+)

```swift
// Code an iOS developer writes with Swift Export:

let viewModel = AuthViewModel()

// ✅ Native Swift types
let age: Int32? = user.age
let name: String? = user.name

// ✅ Natural async/await
let user = try await viewModel.login(username: "john", password: "pass")

// ✅ Swift enums with exhaustive checking
switch state {
case .loading:
    showLoading()
case .success(let data):
    display(data)
case .error(let message):
    showError(message)
// Compiler error if a case is missing!
}
```

**Benefits:**
- ⚡ **40% faster** compile time [[Ref: Swift Export Performance]](./REFERENCES.md#swift-export-vs-objective-c-bridge)
- 🎯 **Type-safe** nullable mapping
- 💅 **Idiomatic** Swift code
- 🚀 **Modern** async/await support

**WHEN TO USE:** Always (default for all KMP projects from 2025) [[Ref: Kotlin 2.3.0]](./REFERENCES.md#swift-export-adoption-rate)

**⚠️ NOTE (April Research Phase):** Swift Export is becoming **STABLE** in Kotlin 2.3.x.

---

## 2️⃣ SKIE - WHY?

### 🔴 Problem: What is Swift Export still missing?

Swift Export solves 80% of problems, BUT:

```kotlin
// Kotlin code
class ViewModel {
    val uiState: StateFlow<UiState>
    sealed class UiState { ... }
}
```

```swift
// Swift WITHOUT SKIE:
let viewModel = ViewModel()

// ❌ StateFlow is still a Kotlin object
// Cannot use 'for await'
viewModel.uiState.collect { state in
    // Closure-based, no Swift concurrency
}

// ❌ Sealed class is still type-erased
// No exhaustive switch
```

### ✅ Solution: SKIE (Swift Kotlin Interface Enhancer)

```swift
// Swift WITH SKIE:

// ✅ StateFlow → Automatic AsyncSequence
for await state in viewModel.uiState {
    render(state)
}

// ✅ Sealed class → Swift enum
switch state {
case .loading: showLoading()
case .success(let data): show(data)
case .error(let msg): showError(msg)
}
```

**What SKIE does:**
- `Flow<T>` → `AsyncSequence<T>`
- `sealed class` → Swift `enum` with associated values
- Suspend lambdas → `async` closures
- Better nullability handling

**WHEN TO USE:** When using Flow or sealed classes in shared code.

---

## 3️⃣ CInterop - WHY?

### 🔴 Problem: Shared code needs platform APIs

**Scenario:** App needs to get GPS location

```kotlin
// commonMain - ❌ NO common GPS API
class LocationViewModel {
    fun getLocation() {
        // ??? How to call GPS?
        // iOS: CLLocationManager
        // Android: LocationManager
        // COMPLETELY DIFFERENT!
    }
}
```

**3 Options to solve this:**

#### Option A: Expect/Actual (Too much boilerplate)

```kotlin
// commonMain
expect class LocationService {
    suspend fun getLocation(): Location
}

// iosMain
actual class LocationService {
    actual suspend fun getLocation(): Location {
        // ??? Write implementation here
        // But how to call CLLocationManager?
    }
}
```

❌ **Issue:** Still doesn't solve how to call iOS API!

#### Option B: Interface + DI (Good for complex cases)

```kotlin
// commonMain
interface ILocationService {
    suspend fun getLocation(): Location
}

// iosMain - BUT STILL NEEDS A WAY TO CALL iOS!
class IOSLocationService : ILocationService {
    override suspend fun getLocation(): Location {
        // ??? Need to call CLLocationManager FROM KOTLIN
    }
}
```

### ✅ Solution: CInterop

**CInterop allows Kotlin to call C/Objective-C directly**

```kotlin
// iosMain with CInterop
import platform.CoreLocation.*  // ← Magic happens here!

class IOSLocationService : ILocationService {
    private val locationManager = CLLocationManager()  // ← iOS class!

    override suspend fun getLocation(): Location {
        return suspendCoroutine { continuation ->
            locationManager.requestLocation()  // ← Calling iOS API!

            locationManager.delegate = object : CLLocationManagerDelegateProtocol {
                override fun didUpdateLocations(locations: List<*>) {
                    val loc = locations.first() as CLLocation
                    continuation.resume(Location(loc.latitude, loc.longitude))
                }
            }
        }
    }
}
```

**FLOW:**
```
Kotlin Code
   ↓
CInterop Bridge (.def file)
   ↓
Objective-C Framework
   ↓
iOS Native API (CLLocationManager)
   ↓
Callback to Kotlin
```

**WHEN TO USE:**
- ✅ Access iOS system frameworks (CoreLocation, AVFoundation, Security)
- ✅ Call Objective-C libraries
- ❌ DO NOT use for Pure Swift libraries (use Adapter pattern)

---

## 4️⃣ Adapter Pattern (for 3rd Party Swift Libs) - WHY?

### 🔴 Problem: CInterop doesn't work with Pure Swift

**Scenario:** You want to use CryptoSwift (a popular encryption library on iOS)

```swift
// CryptoSwift - Pure Swift library
import CryptoSwift

let encrypted = try AES(key: key).encrypt(data)
```

```kotlin
// iosMain - ❌ CInterop DOES NOT WORK!
import CryptoSwift  // ← ERROR! CInterop only understands Objective-C

fun encrypt(data: String): String {
    // ??? Cannot call CryptoSwift from Kotlin!
}
```

**Why?**
- CInterop only binds with **Objective-C** (C-compatible)
- CryptoSwift is written in **Pure Swift** (Swift structs, protocols, generics)
- Swift structs ≠ Objective-C classes
- No way to use CInterop!

### ✅ Solution: Adapter Pattern + DI

**Step 1: Kotlin defines Interface**
```kotlin
// commonMain
interface ICryptoService {
    fun encrypt(data: String): String
}

class SecureDataUseCase(
    private val crypto: ICryptoService  // ← Dependency
) {
    fun savePassword(pwd: String) {
        val encrypted = crypto.encrypt(pwd)
        // ...
    }
}
```

**Step 2: Swift creates Adapter**
```swift
// iOS App
import CryptoSwift
import SharedModule

class CryptoSwiftAdapter: ICryptoService {
    func encrypt(data: String) -> String {
        // ✅ Call CryptoSwift here!
        let encrypted = try! AES(key: key).encrypt(Array(data.utf8))
        return encrypted.toBase64()
    }
}
```

**Step 3: Inject into Kotlin**
```swift
// App startup
let cryptoAdapter = CryptoSwiftAdapter()
KoinHelper.initKoin(cryptoService: cryptoAdapter)
```

**FLOW:**
```
Kotlin Use Case
   ↓ calls
ICryptoService interface
   ↓ runtime DI
CryptoSwiftAdapter (Swift)
   ↓ calls
CryptoSwift library (Pure Swift)
```

**Benefits:**
- ✅ Kotlin doesn't know CryptoSwift exists (loose coupling)
- ✅ Easy to test (mock ICryptoService)
- ✅ Can swap libraries later
- ✅ Not dependent on Objective-C bridge

**WHEN TO USE:**
- ✅ When using Pure Swift libraries (Alamofire, Kingfisher, Lottie, etc.)
- ✅ When flexibility to change implementation is needed
- ✅ When you want to unit test Kotlin code independently

---

## 5️⃣ Koin (Dependency Injection) - WHY?

### 🔴 Problem: Complex Dependencies

**Scenario:** ViewModel needs many dependencies

```kotlin
// ❌ Without DI - Hard to maintain
class DashboardViewModel(
    private val userRepo: UserRepository,
    private val locationService: LocationService,
    private val analytics: AnalyticsService,
    private val logger: Logger
) {
    // ...
}

// ❌ Creating instance - nightmare!
val userRepo = UserRepository(
    api = ApiService(httpClient = HttpClient()),
    database = Database(driver = SqliteDriver())
)
val locationService = LocationService()
val analytics = FirebaseAnalytics()
val logger = ConsoleLogger()

val viewModel = DashboardViewModel(userRepo, locationService, analytics, logger)
```

**Problems:**
- 🤯 Complex instance creation
- 🪲 Easy to forget dependencies
- 😵 Hard to test (cannot mock)
- 🔄 Duplicate dependencies (creating multiple instances simultaneously)

### ✅ Solution: Koin

```kotlin
// Define modules
val appModule = module {
    single { ApiService(get()) }
    single { UserRepository(get(), get()) }
    viewModel { DashboardViewModel(get(), get(), get(), get()) }
}

// Setup once
startKoin {
    modules(appModule)
}

// Use anywhere
val viewModel: DashboardViewModel = koinViewModel()
// ✅ All dependencies automatically injected!
```

**Benefits:**
- ✅ **Single source of truth** for dependencies
- ✅ **Lazy initialization** (create only when needed)
- ✅ **Scoped lifecycle** (singleton, factory, viewModel)
- ✅ **Easy testing** (swap modules in tests)
- ✅ **Cross-platform** (iOS + Android)

**WHEN TO USE:** Always (every project with > 3 dependencies)

---

## 6️⃣ Context Parameters (Kotlin 2.2+) - WHY?

### 🔴 Problem: Android Context leaking

**Scenario:** Shared code needs Android Context to access resources

```kotlin
// ❌ OLD WAY - Memory leak risk!
object AppContext {
    lateinit var context: Context  // ← DANGEROUS! Can leak!
}

fun saveToPreferences(key: String, value: String) {
    val prefs = AppContext.context.getSharedPreferences(...)
    // ❌ Context could leak if Activity is destroyed
}
```

### ✅ Solution: Context Parameters

```kotlin
// commonMain
expect interface AppContext

// Business logic
fun saveToPreferences(
    key: String,
    value: String,
    context(AppContext)  // ← Type-safe, scoped
) {
    // Access appContext here
}

// Android
with(this as Context) {
    saveToPreferences("key", "value")
}
```

**Benefits:**
- ✅ **No memory leaks** (scoped to call site)
- ✅ **Type-safe** (compiler checks)
- ✅ **Explicit** (clear what needs context)

---

## 7️⃣ Room KMP - WHY?

### 🔴 Problem: Database fragmentation

**Before Room KMP:**

```kotlin
// iOS: Use SQLDelight
// androidMain
val androidDB = SQLDelight(AndroidDriver(...))

// iosMain
val iosDB = SQLDelight(NativeDriver(...))

// ⚠️  PROBLEMS:
// - SQL queries not type-safe
// - Hard to maintain 2 drivers
// - Complex migration scripts
```

### ✅ Solution: Room KMP (Official Google)

```kotlin
// commonMain - SAME CODE!
@Entity
data class User(
    @PrimaryKey val id: String,
    val name: String
)

@Dao
interface UserDao {
    @Query("SELECT * FROM users")
    suspend fun getAllUsers(): List<User>
}

@Database(entities = [User::class], version = 1)
abstract class AppDatabase : RoomDatabase()
```

**Benefits:**
- ✅ **Type-safe** queries (compile-time check)
- ✅ **Official Google support** (long-term maintained)
- ✅ **Auto-migration** (version management)
- ✅ **Same API** for iOS + Android

**WHEN TO USE:** When needing a local database (replaces SQLDelight).

---

## 🎯 Decision Tree: When to use what?

### Accessing Platform APIs from Shared:

```
Need platform API?
    │
    ├── iOS System Framework? (CoreLocation, AVFoundation)
    │   └── ✅ Use CInterop (.def file)
    │
    ├── Pure Swift Library? (Alamofire, CryptoSwift)
    │   └── ✅ Use Adapter Pattern + DI
    │
    ├── Android API? (GPS, Sensors, Notifications)
    │   └── ✅ Use Interface + DI
    │
    └── Simple utility? (UUID, Logger)
        └── ✅ Use Expect/Actual
```

### Organizing Dependencies:

```
Have many dependencies?
    ├── YES → ✅ Use Koin
    └── NO → Manual creation might be OK
```

### iOS Interop:

```
Calling Kotlin from Swift?
    ├── Modern project (2025+) → ✅ Swift Export + SKIE
    └── Legacy (< 2024) → ⚠️  Objective-C headers
```

---

## 📊 Summary Comparison

| Technology | Problem it solves | When NOT to use |
|-----------|---------------------|-------------------|
| **Swift Export** | Kotlin → Swift natural API | Never (always use) |
| **SKIE** | Flow, sealed class → Swift | If not using Flow/sealed |
| **CInterop** | Kotlin calling iOS frameworks | Pure Swift libraries |
| **Adapter Pattern** | Kotlin using Swift libraries | iOS frameworks (use CInterop) |
| **Koin** | Dependency management | Tiny projects (< 3 deps) |
| **Context Parameters** | Safe Android Context | Simple cases (Expect/Actual OK) |
| **Room KMP** | Cross-platform database | NoSQL or remote-only apps |

---

## 🚀 Recommendations for New Projects (Research Phase)

### ✅ ALWAYS Use:
1. **Swift Export** (instead of Objective-C bridge)
2. **SKIE** (if using Flow or sealed classes)
3. **Koin** (for DI)
4. **Compose Multiplatform 1.8.0+** (iOS Stable since May 2025 🎉)

### ✅ Use when needed:
4. **CInterop** (when needing iOS system frameworks)
5. **Adapter Pattern** (when needing Pure Swift libraries)
6. **Room KMP** (when needing local database)

### ⚠️  Avoid:
- Objective-C bridge (legacy)
- Global singletons (memory leaks)
- Expect/Actual overuse (prefer Interface + DI)

---

**Questions?** Go back to [README.md](./README.md) to see real-world demos!
