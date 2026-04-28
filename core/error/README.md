# core:error

Configurable error handling module with strategy pattern and type-safe string resource keys.

## Overview

This module provides error handling with:
- Backend-agnostic API support
- Type-safe configuration with compile-time checking
- Centralized constant definitions
- Multiple built-in strategies (standard, strict, lenient, retry-focused, e-commerce)
- Custom string resource key mapping

---

## Quick Start

### 1. Basic Setup (Default Configuration)

```kotlin
// DI module (composeApp/di/AppModule.kt)
single<ErrorNormalizer> {
    AppErrorNormalizer() // Uses ConfigurableErrorNormalizer internally
}
```

**Required strings.xml:**
```xml
<string name="error_session_expired">Your session has expired</string>
<string name="error_server">Server error occurred</string>
<string name="error_not_found">Resource not found</string>
<!-- See ERROR_KEY_CONFIG_GUIDE.md for full list -->
```

### 2. Custom String Keys (Type-Safe)

```kotlin
single<ErrorNormalizer> {
    val config = ErrorKeyConfig(
        sessionExpired = "auth_session_expired",
        server = "server_error_message",
        notFound = "resource_not_found"
    )

    val mapper = StringKeyMapper.fromConfig(config)
    ConfigurableErrorNormalizer.standard(mapper)
}
```

### 3. Different Strategy

```kotlin
single<ErrorNormalizer> {
    // Banking app - strict error handling
    ConfigurableErrorNormalizer.strict()

    // Social media - lenient error handling
    ConfigurableErrorNormalizer.lenient()

    // Offline-first - retry-focused
    ConfigurableErrorNormalizer.retryFocused()

    // Shopping app - e-commerce specific
    ConfigurableErrorNormalizer.ecommerce()
}
```

---

## Architecture

### Components

```
core:error/
├── model/
│   ├── ApiError.kt              # Serializable error model
│   ├── ErrorSeverity.kt         # UI severity levels
│   ├── ErrorAction.kt           # Actions to trigger
│   └── ErrorKeyConfig.kt        # Type-safe key configuration
├── normalizer/
│   ├── ErrorNormalizer.kt       # Interface
│   ├── ConfigurableErrorNormalizer.kt   # Main implementation ⭐
│   └── BaseErrorNormalizer.kt   # Deprecated (use ConfigurableErrorNormalizer)
├── strategy/
│   ├── ErrorMappingStrategy.kt  # Strategy interface
│   ├── RuleBasedStrategy.kt     # Rule engine implementation
│   ├── BuiltInStrategies.kt     # 5 pre-built strategies
│   └── StringKeyMapper.kt       # String key mapping
└── internal/
    └── DefaultErrorKeys.kt      # Internal constants (26 keys)
```

### Key Concepts

#### 1. ErrorNormalizer
Transforms HTTP errors into structured `ApiError` objects with:
- `messageKey`: String resource key for UI
- `severity`: How critical the error is (LOW, MEDIUM, HIGH, CRITICAL)
- `action`: What to do (NONE, LOGOUT, RETRY, DEEP_LINK, OPEN_WEB)

#### 2. Error Mapping Strategies
5 built-in strategies for different app types:

| Strategy | Use Case | Example |
|----------|----------|---------|
| `standard()` | General apps | Balanced error handling |
| `strict()` | Banking, Healthcare | High severity for most errors |
| `lenient()` | Social media | Low severity, don't alarm users |
| `retryFocused()` | Offline-first | Emphasize retry actions |
| `ecommerce()` | Shopping apps | E-commerce specific (402, 409, 410) |

#### 3. ErrorKeyConfig (Type-Safe)
Configure string resource keys with compile-time safety:

```kotlin
val config = ErrorKeyConfig(
    sessionExpired = "auth_session_expired",
    server = "server_error",
    notFound = "not_found_error"
)
```

#### 4. StringKeyMapper (Flexible)
Map default keys to custom keys:

```kotlin
// Map-based
val mapper = StringKeyMapper.fromMap(mapOf(
    "error_server" to "custom_server_error"
))

// Prefix-based
val mapper = StringKeyMapper.withPrefix("msg.errors.")

// Custom logic
val mapper = StringKeyMapper { defaultKey ->
    defaultKey.removePrefix("error_").let { "errors.$it" }
}
```

#### 5. DefaultErrorKeys (Internal)
**Single Source of Truth** for all error key constants.
- 26 constants (e.g., `SESSION_EXPIRED`, `SERVER`, `NETWORK`)
- Used internally by ErrorKeyConfig, StringKeyMapper, BuiltInStrategies
- Prevents typos and magic strings
- **You don't need to use this directly!**

---

## Usage Examples

### Banking App - Strict Strategy + Custom Keys

```kotlin
val bankingKeys = ErrorKeyConfig(
    sessionExpired = "security.session_timeout",
    accessDenied = "security.access_forbidden",
    serverCritical = "system.internal_error"
)

val mapper = StringKeyMapper.fromConfig(bankingKeys)
val normalizer = ConfigurableErrorNormalizer.strict(mapper)
```

### E-commerce App - Prefixed Keys

```kotlin
val config = ErrorKeyConfig().withPrefix("msg.errors.")
val mapper = StringKeyMapper.fromConfig(config)
val normalizer = ConfigurableErrorNormalizer.ecommerce(mapper)
```

### Custom Strategy

```kotlin
val customStrategy = RuleBasedStrategy.create {
    rule {
        whenExactly(401)
        severity(ErrorSeverity.CRITICAL)
        action(ErrorAction.LOGOUT)
        message("please_login_again")
        priority(100)
    }

    rule {
        whenInRange(500..599)
        severity(ErrorSeverity.HIGH)
        action(ErrorAction.RETRY)
        message("server_error_retry")
        priority(90)
    }
}

val normalizer = ConfigurableErrorNormalizer(customStrategy)
```

---

## Network Integration

### In BaseRemoteDataSource

```kotlin
class UserRemoteDataSource(
    private val errorNormalizer: ErrorNormalizer
) : BaseRemoteDataSource() {

    override suspend fun handleError(
        statusCode: Int?,
        apiError: ApiError?
    ): ApiError {
        return errorNormalizer.normalize(statusCode, apiError)
    }
}
```

---

## Testing

```kotlin
@Test
fun `strict strategy treats 500 as critical`() {
    val normalizer = ConfigurableErrorNormalizer.strict()

    val result = normalizer.normalize(httpStatusCode = 500, apiError = null)

    assertEquals(ErrorSeverity.CRITICAL, result.severity)
    assertEquals("error_server_critical", result.messageKey)
}

@Test
fun `custom keys are used correctly`() {
    val config = ErrorKeyConfig(
        sessionExpired = "custom_auth_error"
    )
    val mapper = StringKeyMapper.fromConfig(config)
    val normalizer = ConfigurableErrorNormalizer.standard(mapper)

    val result = normalizer.normalize(httpStatusCode = 401, apiError = null)

    assertEquals("custom_auth_error", result.messageKey)
}
```

---

## Dependencies

```kotlin
dependencies {
    implementation(project(":core:logger"))  // Logging support
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")
}
```

---

## Migration from BaseErrorNormalizer

**BaseErrorNormalizer is deprecated.** Use ConfigurableErrorNormalizer instead.

### Before (Deprecated)
```kotlin
val normalizer = BaseErrorNormalizer()
```

### After (Recommended)
```kotlin
val normalizer = ConfigurableErrorNormalizer.standard()
```

**Migration benefits:**
- More flexible (5 strategies vs 1)
- Custom string keys support
- Better maintainability
- No code duplication

---

## Documentation

- **[ERROR_KEY_CONFIG_GUIDE.md](../../doc/ERROR_KEY_CONFIG_GUIDE.md)** - Complete ErrorKeyConfig guide
- **[ERROR_MAPPING_STRATEGIES_GUIDE.md](./ERROR_MAPPING_STRATEGIES_GUIDE.md)** - Strategy pattern guide
- **[COMPLETE_REFACTOR_FINAL.md](../../doc/COMPLETE_REFACTOR_FINAL.md)** - Architecture review

---

## Architecture Benefits

| Feature | Implementation |
|---------|----------------|
| **Type Safety** | ErrorKeyConfig with compile-time checking |
| **Zero Magic Strings** | DefaultErrorKeys (Single Source of Truth) |
| **Flexibility** | 5 strategies + custom strategy support |
| **Customization** | StringKeyMapper for any naming convention |
| **Consistency** | All strategies use same API |
| **Maintainability** | Single place to update key constants |

