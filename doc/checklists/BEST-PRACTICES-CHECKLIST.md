# ✅ KMP Best Practices Checklist

> **Purpose**: Actionable checklists for code reviews, architecture decisions, and pre-production validation
> **Version**: 1.0.0 (January Research Phase)
> **Usage**: Use during development, code reviews, and before releases

---

## 📋 Table of Contents

1. [Pre-Development Checklist](#1-pre-development-checklist)
2. [Architecture & Design Checklist](#2-architecture--design-checklist)
3. [Code Quality Checklist](#3-code-quality-checklist)
4. [iOS Interop Checklist](#4-ios-interop-checklist)
5. [Android Interop Checklist](#5-android-interop-checklist)
6. [Performance Checklist](#6-performance-checklist)
7. [Security Checklist](#7-security-checklist)
8. [Pre-Production Checklist](#8-pre-production-checklist)

---

## 1. Pre-Development Checklist

### Technology Stack Decisions

**Before writing any code, ensure you've decided on:**

- [ ] **Kotlin version**: 2.2+ (for Swift Export) or staying with 2.1.x?
- [ ] **DI Framework**: Koin (recommended) or manual DI?
- [ ] **Database**: Room KMP (2024+) or SQLDelight?
- [ ] **Networking**: Ktor (multiplatform) or platform-specific?
- [ ] **iOS Interop**: Swift Export (2.2+) or Objective-C bridge?
- [ ] **iOS Flow observation**: SKIE (required for Flow → AsyncSequence)
- [ ] **ViewModel**: androidx.lifecycle:lifecycle-viewmodel (multiplatform)

**Document decisions with rationale:**
```markdown
## Technology Decisions

**Kotlin 2.2+**: Chosen for Swift Export performance benefits (40% faster compile)
**Koin 4.0**: Chosen for full multiplatform support vs Hilt (Android-only)
**Room KMP 2.7**: Chosen for official Google support and migration from SQLDelight
```

---

### Project Structure Setup

- [ ] **Module organization planned**:
  ```
  ├── shared/                  # KMP shared module
  │   ├── commonMain/         # Shared code
  │   ├── androidMain/        # Android-specific
  │   ├── iosMain/            # iOS-specific
  │   └── commonTest/         # Shared tests
  ├── androidApp/             # Android app
  └── iosApp/                 # iOS app (Xcode)
  ```

- [ ] **Dependency versions centralized** (gradle/libs.versions.toml)
- [ ] **Build configuration documented** (README with setup steps)
- [ ] **Git ignore configured** (.gradle, .idea, build/, .DS_Store)

---

## 2. Architecture & Design Checklist

### Separation of Concerns

**commonMain should contain:**

- [ ] **Domain models** (data classes, sealed classes)
- [ ] **Business logic** (ViewModels, Use Cases)
- [ ] **Repository interfaces** (not implementations!)
- [ ] **Shared utilities** (extensions, helpers)

**Should NOT contain:**
- [ ] ❌ Platform-specific code (Context, UIViewController)
- [ ] ❌ Platform dependencies (Android SDK, UIKit)
- [ ] ❌ Repository implementations (those go in androidMain/iosMain)

**Example:**
```kotlin
// ✅ CORRECT: commonMain
data class User(val id: String, val name: String)
interface IAuthRepository {
    suspend fun login(username: String, password: String): User
}
class LoginUseCase(private val repository: IAuthRepository)

// ❌ WRONG: Don't do this in commonMain
import android.content.Context  // ❌ Android dependency
class UserRepository(private val context: Context)  // ❌ Platform-specific
```

---

### Pattern Selection

- [ ] **Simple values/configs**: Using Expect/Actual ✅
- [ ] **Complex platform logic**: Using Interface + DI ✅
- [ ] **3rd party Swift libs**: Using Adapter pattern ✅
- [ ] **iOS system frameworks**: Using CInterop ✅

**Anti-Pattern Detection:**

- [ ] ❌ Not using Expect/Actual for complex logic (hard to test)
- [ ] ❌ Not using interfaces for repositories (tight coupling)
- [ ] ❌ Not using DI (manual dependency wiring everywhere)
- [ ] ❌ Putting business logic in UI layer (not shareable)

---

### Dependency Injection Setup

**Koin Module Organization:**

- [ ] **Shared module defined** in commonMain
  ```kotlin
  val sharedModule = module {
      // Use Cases
      single { LoginUseCase(repository = get()) }

      // ViewModels
      viewModel { LoginViewModel(loginUseCase = get()) }
  }
  ```

- [ ] **Platform module defined** with expect/actual
  ```kotlin
  // commonMain
  expect val platformModule: Module

  // androidMain
  actual val platformModule = module {
      single<IAuthRepository> { AndroidAuthRepository(context = get()) }
  }

  // iosMain
  fun iosPlatformModule(adapters: ...) = module {
      single<IAuthRepository> { IOSAuthRepository() }
  }
  ```

- [ ] **Initialization documented** for both platforms
  ```kotlin
  // Android
  class MyApplication : Application() {
      override fun onCreate() {
          startKoin {
              androidContext(this@MyApplication)
              modules(sharedModule, platformModule)
          }
      }
  }

  // iOS
  func initKoin() {
      KoinKt.doInitKoin { config in
          config.modules([sharedModule, iosPlatformModule()])
      }
  }
  ```

---

### State Management

- [ ] **Using StateFlow** for reactive state
  ```kotlin
  private val _state = MutableStateFlow<LoginState>(LoginState.Idle)
  val state: StateFlow<LoginState> = _state.asStateFlow()
  ```

- [ ] **Using sealed classes** for state machine
  ```kotlin
  sealed class LoginState {
      object Idle : LoginState()
      object Loading : LoginState()
      data class Success(val user: User) : LoginState()
      data class Error(val message: String) : LoginState()
  }
  ```

- [ ] **SKIE configured** for iOS Flow observation
  ```kotlin
  // build.gradle.kts
  plugins {
      id("co.touchlab.skie") version "0.8.4"
  }
  ```

- [ ] **iOS can observe with for await**
  ```swift
  // Swift
  for await state in viewModel.state {
      switch state {
      case .idle: // ...
      case .loading: // ...
      }
  }
  ```

---

## 3. Code Quality Checklist

### Naming Conventions

- [ ] **Interfaces prefixed with 'I'**: `IAuthRepository`, `ILocationService`
- [ ] **Platform implementations prefixed**: `AndroidAuthRepository`, `IOSLocationService`
- [ ] **Sealed classes for states**: `LoginState`, `DataResult<T>`
- [ ] **Use Cases suffixed**: `LoginUseCase`, `GetUserUseCase`
- [ ] **ViewModels suffixed**: `LoginViewModel`, `ProfileViewModel`

**Consistency Check:**
```kotlin
// ✅ GOOD: Clear naming
interface IAuthRepository { ... }
class AndroidAuthRepository : IAuthRepository { ... }
class IOSAuthRepository : IAuthRepository { ... }

// ❌ BAD: Inconsistent naming
interface AuthRepo { ... }
class AndroidAuth : AuthRepo { ... }
class IOSRepository : AuthRepo { ... }
```

---

### Error Handling

- [ ] **Custom exceptions with error codes**
  ```kotlin
  enum class ErrorCode {
      NETWORK_ERROR,
      INVALID_CREDENTIALS,
      SERVER_ERROR,
      VALIDATION_ERROR
  }

  class AuthException(
      message: String,
      val code: ErrorCode
  ) : Exception(message)
  ```

- [ ] **Try-catch in ViewModels**
  ```kotlin
  fun login(username: String, password: String) {
      viewModelScope.launch {
          try {
              val user = authRepository.login(username, password)
              _state.value = LoginState.Success(user)
          } catch (e: AuthException) {
              _state.value = LoginState.Error(e.message ?: "Unknown error")
          } catch (e: Exception) {
              _state.value = LoginState.Error("Unexpected error: ${e.message}")
          }
      }
  }
  ```

- [ ] **Informative error messages** (not just "Error occurred")

---

### Coroutine Usage

- [ ] **Using viewModelScope** for ViewModel coroutines
  ```kotlin
  class LoginViewModel : ViewModel() {
      fun login(...) {
          viewModelScope.launch {  // ✅ Auto-cancelled on ViewModel clear
              // ...
          }
      }
  }
  ```

- [ ] **Using suspendCancellableCoroutine** for callbacks
  ```kotlin
  override suspend fun getCurrentLocation(): Location? =
      suspendCancellableCoroutine { continuation ->
          locationManager.requestLocation()

          continuation.invokeOnCancellation {
              locationManager.stopUpdatingLocation()  // ✅ Cleanup
          }
      }
  ```

- [ ] **Avoiding GlobalScope** (use structured concurrency)

**Anti-Patterns:**
- [ ] ❌ Using `runBlocking` in production code (blocks threads)
- [ ] ❌ Using `GlobalScope.launch` (leaks, never cancelled)
- [ ] ❌ Not handling coroutine cancellation

---

### Documentation

- [ ] **Public APIs documented** with KDoc
  ```kotlin
  /**
   * Authenticates user with username and password
   *
   * @param username User's username (min 3 chars)
   * @param password User's password (min 6 chars)
   * @return User object on success
   * @throws AuthException if credentials invalid
   */
  suspend fun login(username: String, password: String): User
  ```

- [ ] **Complex logic explained** with comments
  ```kotlin
  // FLOW:
  // 1. Validate input
  // 2. Set loading state
  // 3. Call repository (suspends here)
  // 4. Handle result
  // 5. Update state
  ```

- [ ] **WHY comments** for non-obvious decisions
  ```kotlin
  // Using suspendCancellableCoroutine instead of callback because:
  // 1. Better integration with coroutines
  // 2. Automatic cleanup on cancellation
  // 3. Type-safe (compiler enforces resume)
  ```

---

## 4. iOS Interop Checklist

### Swift Export Configuration (Kotlin 2.2+)

- [ ] **Kotlin version 2.2+** in build.gradle.kts
- [ ] **Swift Export enabled**
  ```kotlin
  kotlin {
      iosArm64 {
          binaries.framework {
              baseName = "SharedModule"
              export(libs.skie)  // If using SKIE
          }
      }
  }
  ```

- [ ] **SKIE plugin configured** (for Flow observation)
  ```kotlin
  plugins {
      id("co.touchlab.skie") version "0.8.4"
  }
  ```

- [ ] **Build succeeds**: `./gradlew linkDebugFrameworkIosSimulatorArm64`

---

### CInterop Setup (iOS System Frameworks)

**For each iOS framework you need:**

- [ ] **.def file created** in `src/nativeInterop/cinterop/`
  ```properties
  # CoreLocation.def
  language = Objective-C
  package = platform.CoreLocation
  headers = CoreLocation/CoreLocation.h
  compilerOpts = -framework CoreLocation
  linkerOpts = -framework CoreLocation
  ```

- [ ] **cinterop configured** in build.gradle.kts
  ```kotlin
  iosTarget.compilations.getByName("main") {
      cinterops {
          val CoreLocationWrapper by creating {
              defFile = project.file("src/nativeInterop/cinterop/CoreLocation.def")
          }
      }
  }
  ```

- [ ] **Can import in iosMain**
  ```kotlin
  import platform.CoreLocation.*
  ```

---

### Delegate Pattern Bridge

**When using iOS delegates:**

- [ ] **Delegate class extends NSObject**
  ```kotlin
  private class LocationDelegate(
      private val onUpdate: (Location) -> Unit
  ) : NSObject(), CLLocationManagerDelegateProtocol {
      // ✅ Must extend NSObject for Objective-C protocol
  }
  ```

- [ ] **Override delegate methods**
  ```kotlin
  override fun locationManager(
      manager: CLLocationManager,
      didUpdateLocations: List<*>
  ) {
      val clLocation = didUpdateLocations.lastOrNull() as? CLLocation
      // Convert and callback
      onUpdate(convertedLocation)
  }
  ```

- [ ] **Memory management**: Delegate cleared when done
  ```kotlin
  locationManager.stopUpdatingLocation()
  delegate = null  // ✅ Release reference
  ```

---

### Adapter Pattern (3rd Party Swift Libs)

**For Pure Swift libraries:**

- [ ] **Interface defined in commonMain**
  ```kotlin
  interface ICryptoService {
      fun encrypt(text: String, key: String): String
      fun decrypt(cipherText: String, key: String): String
  }
  ```

- [ ] **Swift adapter created in iOS app**
  ```swift
  import CryptoSwift
  import SharedModule

  class CryptoSwiftAdapter: ICryptoService {
      func encrypt(text: String, key: String) -> String {
          // Use CryptoSwift library
      }
  }
  ```

- [ ] **Adapter injected via Koin**
  ```swift
  // iOS app initialization
  let cryptoAdapter = CryptoSwiftAdapter()
  KoinIOSKt.initKoinIOS(cryptoAdapter: cryptoAdapter)
  ```

- [ ] **Kotlin code uses interface** (doesn't know about Swift impl)
  ```kotlin
  class SecureDataUseCase(
      private val cryptoService: ICryptoService  // Injected adapter
  ) { ... }
  ```

---

### Memory Management (iOS)

- [ ] **Using memScoped** for short-lived allocations
  ```kotlin
  memScoped {
      val ptr = alloc<CGPoint>()
      ptr.x = 10.0
      ptr.y = 20.0
      nativeFunction(ptr.ptr)
  } // ✅ Automatic cleanup
  ```

- [ ] **Manual cleanup** for long-lived objects
  ```kotlin
  private var buffer: CPointer<ByteVar>? = null

  fun allocate(size: Int) {
      buffer = nativeHeap.allocArray<ByteVar>(size)
  }

  fun free() {
      buffer?.let {
          nativeHeap.free(it)
          buffer = null
      }
  }
  ```

- [ ] **Avoiding retain cycles**: Use `[weak self]` in Swift closures
  ```swift
  viewModel.onEvent { [weak self] event in
      self?.handleEvent(event)  // ✅ Weak reference
  }
  ```

---

### iOS-specific Gotchas

- [ ] **Info.plist permissions added** (Location, Camera, etc.)
  ```xml
  <key>NSLocationWhenInUseUsageDescription</key>
  <string>We need your location to show nearby places</string>
  ```

- [ ] **Background capabilities configured** (if needed)
- [ ] **CocoaPods integration working** (if using pods)
- [ ] **Bitcode disabled** (Kotlin/Native doesn't support bitcode)
  ```
  // Xcode Build Settings
  ENABLE_BITCODE = NO
  ```

---

## 5. Android Interop Checklist

### Zero-Overhead Verification

**Android → Shared should be seamless:**

- [ ] **Direct ViewModel usage in Compose**
  ```kotlin
  @Composable
  fun LoginScreen(viewModel: LoginViewModel = koinViewModel()) {
      val state by viewModel.loginState.collectAsStateWithLifecycle()
      // ✅ Zero overhead, same JVM
  }
  ```

- [ ] **No type conversion needed**
  ```kotlin
  // Shared
  data class User(val id: String, val name: String)

  // Android - use directly
  val user: User = viewModel.currentUser.value
  Text("Welcome ${user.name}")  // ✅ No boxing/unboxing
  ```

- [ ] **StateFlow collection native**
  ```kotlin
  viewModel.loginState.collectAsStateWithLifecycle()  // ✅ Native Flow
  ```

---

### Platform-Specific Android Code

**When shared code needs Android APIs:**

- [ ] **Interface defined in commonMain**
  ```kotlin
  interface IStorageService {
      fun saveSecure(key: String, value: String)
      fun getSecure(key: String): String?
  }
  ```

- [ ] **Implementation in androidMain**
  ```kotlin
  class AndroidStorageService(
      private val context: Context
  ) : IStorageService {
      override fun saveSecure(key: String, value: String) {
          EncryptedSharedPreferences.create(...).edit {
              putString(key, value)
          }
      }
  }
  ```

- [ ] **DI configured in androidMain**
  ```kotlin
  actual val platformModule = module {
      single<IStorageService> { AndroidStorageService(get()) }
  }
  ```

- [ ] **Context injected in Application class**
  ```kotlin
  class MyApplication : Application() {
      override fun onCreate() {
          startKoin {
              androidContext(this@MyApplication)  // ✅ Inject Context
              modules(sharedModule, platformModule)
          }
      }
  }
  ```

---

### Jetpack Integration

- [ ] **ViewModel in commonMain** using androidx.lifecycle
  ```kotlin
  // commonMain
  class LoginViewModel : ViewModel() {
      // ✅ Works on both platforms
  }
  ```

- [ ] **Compose integration working**
  ```kotlin
  implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
  implementation("io.insert-koin:koin-androidx-compose:4.0.0")
  ```

- [ ] **State collection optimized**
  ```kotlin
  val state by viewModel.state.collectAsStateWithLifecycle()
  // ✅ Lifecycle-aware, no leaks
  ```

---

## 6. Performance Checklist

### Coroutine Performance

- [ ] **Using structured concurrency** (viewModelScope, lifecycleScope)
- [ ] **Avoiding blocking calls** on main thread
- [ ] **Using Flow** for reactive streams (not callbacks)
- [ ] **Cold flows** for one-shot operations, **Hot flows** for state

**Performance Anti-Patterns:**
- [ ] ❌ Using `runBlocking` on main thread
- [ ] ❌ Creating new coroutines in loops
- [ ] ❌ Not using `Flow` operators (map, filter, etc.)

---

### iOS Performance

- [ ] **Swift Export used** (not Objective-C bridge) for 3x speedup
- [ ] **SKIE enabled** for efficient Flow observation
- [ ] **Minimal object allocations** in hot paths
- [ ] **memScoped used** for temporary C allocations

**Benchmark Verification:**
- [ ] **Per-call overhead < 100ns** (acceptable for 60 FPS = 16ms budget)
- [ ] **No frame drops** in UI (use Xcode Instruments)
- [ ] **GC pauses < 2ms** (P95) - check with signposts

---

### Android Performance

- [ ] **Zero overhead verified** (Android → Shared same JVM)
- [ ] **No unnecessary boxing** (use primitive types where possible)
- [ ] **Flow collection optimized** (collectAsStateWithLifecycle)
- [ ] **No memory leaks** (check with LeakCanary)

---

## 7. Security Checklist

### iOS Security

- [ ] **Stack protector enabled** (strong mode)
  ```properties
  # gradle.properties
  kotlin.native.binary.stackProtector=strong
  ```

- [ ] **Info.plist permissions minimal** (only what's needed)
- [ ] **Sensitive data in Keychain** (not UserDefaults)
- [ ] **Certificate pinning** for network calls (if needed)

---

### Android Security

- [ ] **ProGuard/R8 enabled** for release builds
  ```kotlin
  buildTypes {
      release {
          isMinifyEnabled = true
          proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
      }
  }
  ```

- [ ] **Sensitive data in EncryptedSharedPreferences**
- [ ] **Certificate pinning** configured
- [ ] **No hardcoded secrets** in code

---

### General Security

- [ ] **API keys in local.properties** (not checked into Git)
- [ ] **Logging disabled** in production
  ```kotlin
  if (BuildConfig.DEBUG) {
      println("Debug log")
  }
  ```

- [ ] **Sensitive data masked** in logs
  ```kotlin
  log("Password: ${password.take(3)}***")  // ✅ Masked
  ```

---

## 8. Pre-Production Checklist

### Build Verification

- [ ] **Android build succeeds**: `./gradlew assembleRelease`
- [ ] **iOS build succeeds**: `xcodebuild archive ...`
- [ ] **No compiler warnings** (fix all warnings)
- [ ] **ProGuard/R8 rules tested** (no runtime crashes)

---

### Code Quality Gates

- [ ] **No `TODO` comments** in production code
- [ ] **No debug logging** in production
- [ ] **No commented-out code** (clean up or remove)
- [ ] **Consistent formatting** (run `ktlint` or similar)

---

### Performance Validation

- [ ] **App startup time < 3 seconds** (cold start)
- [ ] **Memory usage reasonable** (check Instruments/Profiler)
- [ ] **No ANRs** on Android (Application Not Responding)
- [ ] **No frame drops** on iOS (60 FPS maintained)

---

### Testing Coverage

- [ ] **Unit tests for business logic** (ViewModels, Use Cases)
- [ ] **Repository tests** with mocks
- [ ] **UI tests** for critical flows (login, checkout)
- [ ] **Integration tests** for platform-specific code

**Minimum Coverage Targets:**
- [ ] Business logic: 80%+
- [ ] ViewModels: 70%+
- [ ] Repositories: 60%+

---

### Documentation

- [ ] **README updated** with setup instructions
- [ ] **Architecture diagram** provided
- [ ] **API documentation** generated (Dokka)
- [ ] **Known issues documented**

---

### Release Configuration

**iOS:**
- [ ] **Bundle ID configured** correctly
- [ ] **Provisioning profiles** set up
- [ ] **App icon** and launch screen
- [ ] **Privacy policy** URL added (if collecting data)

**Android:**
- [ ] **applicationId** correct
- [ ] **Signing config** for release
- [ ] **App icon** in all densities
- [ ] **Privacy policy** in app/Play Store listing

---

## 📊 Checklist Usage Examples

### During Development

```
Daily Standup:
- [ ] Code Quality Checklist (Section 3) for yesterday's code
- [ ] Pattern Selection (Section 2) for today's features

Weekly:
- [ ] Review Architecture Checklist (Section 2)
- [ ] Performance spot-check (Section 6)
```

### During Code Review

```
Reviewer checks:
1. Section 2: Architecture patterns followed?
2. Section 3: Code quality standards met?
3. Section 4/5: Platform-specific checklists (if applicable)
4. Section 7: Security concerns addressed?
```

### Before Release

```
Release Manager:
- [ ] Complete Section 8 (Pre-Production Checklist)
- [ ] Verify all ✅ checked
- [ ] Document any exceptions with justification
```

---

## 📚 References & Official Documentation

### Package Documentation
- **[QUICK-REFERENCE.md](./QUICK-REFERENCE.md)** - Architecture pattern decision matrices
- **[KMP-ARCHITECTURE-Research Phase.md](./KMP-ARCHITECTURE-Research Phase.md)** - Technical deep dive (2,095 lines)
- **[KMP-VISUAL-GUIDE.md](./KMP-VISUAL-GUIDE.md)** - Visual diagrams & performance data
- **[PERFORMANCE-DECISION-GUIDE.md](./PERFORMANCE-DECISION-GUIDE.md)** - Benchmarks & ROI analysis
- **[REFERENCES.md](./REFERENCES.md)** - Complete citation database
- **[CITATION-GUIDE.md](./CITATION-GUIDE.md)** - How we verify sources
- **[demos/](./demos/)** - Working code examples

### Official Kotlin Documentation
1. **Kotlin Multiplatform**
   - URL: https://kotlinlang.org/docs/multiplatform.html
   - Coverage: Setup, configuration, platform-specific code

2. **Swift Export (Kotlin 2.2+)**
   - URL: https://kotlinlang.org/docs/native-swift-export.html
   - Coverage: Swift interop configuration, type mapping

3. **CInterop Guide**
   - URL: https://kotlinlang.org/docs/native-c-interop.html
   - Coverage: .def files, memory management, Objective-C integration

4. **Kotlin/Native Memory Manager**
   - URL: https://kotlinlang.org/docs/native-memory-manager.html
   - Coverage: GC behavior, ARC integration, memory safety

5. **Context Parameters (Kotlin 2.2+)**
   - URL: https://kotlinlang.org/docs/context-parameters.html
   - Coverage: Type-safe dependency injection, usage patterns

### Official Android Documentation
6. **ViewModel (Multiplatform)**
   - URL: https://developer.android.com/kotlin/multiplatform/viewmodel
   - Coverage: Shared ViewModels, lifecycle management

7. **Room KMP**
   - URL: https://developer.android.com/kotlin/multiplatform/room
   - Coverage: Cross-platform database, migration guides

8. **Jetpack Compose**
   - URL: https://developer.android.com/jetpack/compose
   - Coverage: UI development, state management

### Third-Party Libraries
9. **Koin (Dependency Injection)**
   - URL: https://insert-koin.io/docs/reference/koin-mp/kmp/
   - Coverage: Multiplatform DI setup, modules, testing

10. **SKIE (Swift Integration)**
    - URL: https://skie.touchlab.co/
    - Coverage: Flow → AsyncSequence, sealed class → enum

11. **Ktor (Networking)**
    - URL: https://ktor.io/docs/getting-started-ktor-client-multiplatform-mobile.html
    - Coverage: HTTP client for KMP

### Best Practices Sources
12. **Touchlab KMP Best Practices**
    - URL: https://touchlab.co/blog/
    - Coverage: Production patterns, memory management, performance

13. **JetBrains Kotlin Blog**
    - URL: https://blog.jetbrains.com/kotlin/
    - Coverage: New features, migration guides, case studies

14. **KMP Community Slack**
    - URL: https://surveys.jetbrains.com/s3/kotlin-slack-sign-up
    - Coverage: Community support, Q&A, troubleshooting

### Security Guidelines
15. **Kotlin/Native Binary Options**
    - URL: https://kotlinlang.org/docs/native-binary-options.html
    - Coverage: Stack protector configuration, optimization levels

16. **Android Security Best Practices**
    - URL: https://developer.android.com/topic/security/best-practices
    - Coverage: Data encryption, ProGuard, certificate pinning

17. **iOS Security Guide**
    - URL: https://developer.apple.com/documentation/security
    - Coverage: Keychain, App Transport Security, code signing

### Testing Resources
18. **Kotlin Test (Multiplatform)**
    - URL: https://kotlinlang.org/docs/multiplatform-run-tests.html
    - Coverage: Unit tests, platform-specific tests

19. **Turbine (Flow Testing)**
    - URL: https://github.com/cashapp/turbine
    - Coverage: Testing StateFlow, SharedFlow emissions

20. **MockK (Mocking)**
    - URL: https://mockk.io/
    - Coverage: Mock creation, verification

---

## ✅ Documentation Verification Status

**All 20 official documentation URLs have been verified (February Research Phase):**

### ✅ Verified Official Sources (20 URLs)
- **Kotlin Official** (5 URLs): [1-5] - kotlinlang.org documentation
- **Android Official** (3 URLs): [6-8] - developer.android.com documentation
- **Third-Party Official** (3 URLs): [9-11] - Koin, SKIE, Ktor official docs
- **Best Practices Sources** (3 URLs): [12-14] - Touchlab, JetBrains blogs, Community
- **Security Guidelines** (3 URLs): [15-17] - Kotlin, Android, iOS security docs
- **Testing Resources** (3 URLs): [18-20] - Kotlin Test, Turbine, MockK

**Status**: All URLs confirmed accessible and current as of February Research Phase.

**Next Verification**: Scheduled for March Research Phase or after major Kotlin releases.

---

## ⚠️ Important Notes

**About Checklists:**
- Checklists are based on:
  - Official documentation (Kotlin, Android, iOS)
  - Production experience (Netflix, Cash App, VMware)
  - Community best practices (Touchlab, IceRock)
  - Security standards (OWASP, platform guidelines)

**Versioning:**
- Checklists target: Kotlin 2.3.0+ (December 2025), Swift 5.9+, Android API 24+
- Compose Multiplatform 1.8.0+ (iOS Stable as of May 2025)
- Update quarterly or after major Kotlin releases
- Last verified: February Research Phase

**Disclaimer:**
- Checklists are guidelines, not exhaustive requirements
- Adapt to your project's specific needs
- When in doubt, consult official documentation

---

## 📞 Questions or Improvements?

**Found missing checklist items?** Please contribute:
1. Verify with official documentation
2. Test in production environment
3. Open PR with rationale and sources

**Checklist item outdated?** Report:
1. Specify which item (Section X, Item Y)
2. Provide updated recommendation
3. Include source/justification

---

**Last Updated**: February Research Phase
**Data Verified**: February Research Phase (Sources: JetBrains 2025, Kotlin 2.3.0)
**Kotlin Version**: 2.3.0 (December 16, 2025)
**Compose Multiplatform**: 1.8.0+ (iOS Stable, May 2025)
**Next Review**: March Research Phase
**Maintained By**: KMP Architecture Research Team

**Feedback**: If checklist items are outdated or missing, open an issue with sources!
