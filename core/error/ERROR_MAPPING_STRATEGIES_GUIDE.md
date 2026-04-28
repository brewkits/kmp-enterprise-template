## Problem Solved

**Before:** Error mapping rules were hardcoded in `BaseErrorNormalizer`:
```kotlin
// Fixed rules - can't customize!
when (code) {
    401, 403 -> ErrorSeverity.CRITICAL
    500..599 -> ErrorSeverity.HIGH
    404 -> ErrorSeverity.MEDIUM
    else -> ErrorSeverity.LOW
}
```

This made it impossible to:
- ❌ Customize severity for specific use cases
- ❌ Change rules based on app flavor (prod/staging/dev)
- ❌ Use different strategies for different features
- ❌ Load rules from remote config
- ❌ A/B test error handling approaches

**After:** Flexible rule-based error mapping system!

## Architecture

```
┌────────────────────────────────────────┐
│   HTTP Code + ApiError (from server)   │
└──────────────┬─────────────────────────┘
               │
               ▼
┌────────────────────────────────────────┐
│    ErrorMappingStrategy                │
│  ┌──────────────────────────────────┐  │
│  │  StandardStrategy (default)      │  │
│  │  StrictStrategy                  │  │
│  │  LenientStrategy                 │  │
│  │  RetryFocusedStrategy            │  │
│  │  EcommerceStrategy               │  │
│  │  CustomStrategy (yours!)         │  │
│  └──────────────────────────────────┘  │
└──────────────┬─────────────────────────┘
               │
               ▼
┌────────────────────────────────────────┐
│   Normalized ApiError                  │
│   (Severity + Action + Message)        │
└────────────────────────────────────────┘
```

## Quick Start

### 1. Use Built-in Strategy

```kotlin
// In your DI module (DataModule.kt)
single<ErrorNormalizer> {
    // Use standard strategy (same as before)
    ConfigurableErrorNormalizer.standard()

    // Or choose different strategy
    // ConfigurableErrorNormalizer.strict()      // For banking apps
    // ConfigurableErrorNormalizer.lenient()     // For social apps
    // ConfigurableErrorNormalizer.ecommerce()   // For shopping apps
}
```

### 2. Define Custom Rules

```kotlin
val customStrategy = RuleBasedStrategy.create {
    rule {
        whenExactly(401)
        severity(ErrorSeverity.CRITICAL)
        action(ErrorAction.LOGOUT)
        message("error_please_signin")
        priority(100)
    }

    rule {
        whenInRange(500..599)
        severity(ErrorSeverity.HIGH)
        action(ErrorAction.RETRY)
        message("error_server")
        priority(90)
    }
}

val normalizer = ConfigurableErrorNormalizer(customStrategy)
```

## Built-in Strategies

### 1. StandardStrategy (Default) ⚖️

Balanced approach - same as current `BaseErrorNormalizer`.

```kotlin
val normalizer = ConfigurableErrorNormalizer.standard()
```

**Rules:**
| HTTP Code | Severity | Action | Message |
|-----------|----------|--------|---------|
| 401 | CRITICAL | LOGOUT | "error_session_expired" |
| 403 | CRITICAL | LOGOUT | "error_access_denied" |
| 503 | LOW | RETRY | "error_service_unavailable" |
| 500-599 | HIGH | NONE | "error_server" |
| 404 | MEDIUM | NONE | "error_not_found" |
| 400, 422 | LOW | NONE | "error_validation" |
| null | MEDIUM | RETRY | "error_network" |
| others | LOW | NONE | "error_generic_with_code" |

**Use when:**
- Standard apps with typical error requirements
- Migrating from `BaseErrorNormalizer` (100% compatible)

### 2. StrictStrategy 🔒

Treats most errors seriously - for sensitive apps.

```kotlin
val normalizer = ConfigurableErrorNormalizer.strict()
```

**Rules:**
| HTTP Code | Severity | Action | Message |
|-----------|----------|--------|---------|
| 401, 403 | CRITICAL | LOGOUT | "error_auth" |
| 500-599 | CRITICAL | NONE | "error_server_critical" |
| 400-499 | HIGH | NONE | "error_client" |
| null | CRITICAL | RETRY | "error_network_critical" |
| others | HIGH | NONE | "error_unknown" |

**Use when:**
- 💰 Banking/Financial apps
- 🏥 Healthcare/Medical apps
- 🔐 Apps handling sensitive data
- Apps where errors must not be missed

### 3. LenientStrategy 😌

Treats most errors gently - for casual apps.

```kotlin
val normalizer = ConfigurableErrorNormalizer.lenient()
```

**Rules:**
| HTTP Code | Severity | Action | Message |
|-----------|----------|--------|---------|
| 401 | MEDIUM | LOGOUT | "error_please_login" |
| 503, 500-502 | LOW | RETRY | "error_try_again" |
| all others | LOW | NONE | "error_something_wrong" |

**Use when:**
- 📱 Social media apps
- 📰 News/Content apps
- 🎮 Gaming apps (casual)
- Apps where errors are common/expected

### 4. RetryFocusedStrategy 🔄

Emphasizes retry for better user experience.

```kotlin
val normalizer = ConfigurableErrorNormalizer.retryFocused()
```

**Rules:**
| HTTP Code | Severity | Action | Message |
|-----------|----------|--------|---------|
| 401 | CRITICAL | LOGOUT | "error_session_expired" |
| null | LOW | RETRY | "error_network_retry" |
| 500-599 | MEDIUM | RETRY | "error_server_retry" |
| 408, 429 | LOW | RETRY | "error_retry_later" |
| others | LOW | NONE | "error_generic" |

**Use when:**
- 📶 Offline-first apps
- 🔄 Background sync services
- 🌍 Apps used in areas with poor connectivity
- Apps where retries are common

### 5. EcommerceStrategy 🛒

Tailored for shopping/marketplace apps.

```kotlin
val normalizer = ConfigurableErrorNormalizer.ecommerce()
```

**Rules:**
| HTTP Code | Severity | Action | Message |
|-----------|----------|--------|---------|
| 401 | CRITICAL | LOGOUT | "error_please_signin" |
| 402 | MEDIUM | OPEN_WEB | "error_payment_required" |
| 409 | MEDIUM | NONE | "error_item_unavailable" |
| 410 | MEDIUM | NONE | "error_product_discontinued" |
| 422 | LOW | NONE | "error_cart_invalid" |
| 500-599 | HIGH | RETRY | "error_checkout_failed_retry" |
| others | LOW | NONE | "error_generic" |

**Use when:**
- 🛍️ E-commerce apps
- 🏪 Marketplace apps
- 💳 Payment-focused apps
- Shopping cart features

## Custom Rule Examples

### Example 1: Gaming App Rules

```kotlin
val gamingStrategy = RuleBasedStrategy.create {
    // Authentication - softer approach
    rule {
        whenExactly(401)
        severity(ErrorSeverity.MEDIUM)
        action(ErrorAction.LOGOUT)
        message("error_session_ended")
        priority(100)
        describe("Session expired - not critical for games")
    }

    // Server errors - allow retry, low severity
    rule {
        whenInRange(500..599)
        severity(ErrorSeverity.LOW)
        action(ErrorAction.RETRY)
        message("error_game_server_busy")
        priority(90)
        describe("Game servers busy - retry")
    }

    // Rate limiting - common in games
    rule {
        whenExactly(429)
        severity(ErrorSeverity.LOW)
        action(ErrorAction.RETRY)
        message("error_too_many_requests")
        priority(85)
        describe("Rate limited")
    }

    // Conflict - already completed
    rule {
        whenExactly(409)
        severity(ErrorSeverity.LOW)
        action(ErrorAction.NONE)
        message("error_already_completed")
        priority(80)
        describe("Quest already done")
    }

    // Default - very lenient
    rule {
        whenCode { true }
        severity(ErrorSeverity.LOW)
        action(ErrorAction.NONE)
        message("error_try_again")
        priority(0)
    }
}
```

### Example 2: News App Rules

```kotlin
val newsStrategy = RuleBasedStrategy.create {
    // Auth - medium severity only
    rule {
        whenExactly(401)
        severity(ErrorSeverity.MEDIUM)
        action(ErrorAction.LOGOUT)
        message("error_please_login")
        priority(100)
    }

    // Paywall - specific to news apps
    rule {
        whenExactly(402)
        severity(ErrorSeverity.MEDIUM)
        action(ErrorAction.OPEN_WEB)
        message("error_subscribe_to_read")
        priority(95)
    }

    // Not found - article removed
    rule {
        whenExactly(404)
        severity(ErrorSeverity.LOW)
        action(ErrorAction.NONE)
        message("error_article_not_found")
        priority(90)
    }

    // Everything else - low severity
    rule {
        whenCode { true }
        severity(ErrorSeverity.LOW)
        action(ErrorAction.RETRY)
        message("error_loading_content")
        priority(0)
    }
}
```

### Example 3: Conditional Strategy (Based on Build Flavor)

```kotlin
// In DI module
single<ErrorNormalizer> {
    val strategy = when (BuildConfig.FLAVOR) {
        "production" -> BuiltInStrategies.strict()
        "staging" -> BuiltInStrategies.standard()
        "development" -> BuiltInStrategies.lenient()
        else -> BuiltInStrategies.standard()
    }
    ConfigurableErrorNormalizer(strategy)
}
```

### Example 4: Feature-Specific Strategy

```kotlin
// Different strategies for different features
class PaymentErrorNormalizer : ErrorNormalizer {
    private val delegate = ConfigurableErrorNormalizer.ecommerce()

    override fun normalize(httpStatusCode: Int?, apiError: ApiError?): ApiError {
        return delegate.normalize(httpStatusCode, apiError)
    }
}

class ContentErrorNormalizer : ErrorNormalizer {
    private val delegate = ConfigurableErrorNormalizer.lenient()

    override fun normalize(httpStatusCode: Int?, apiError: ApiError?): ApiError {
        return delegate.normalize(httpStatusCode, apiError)
    }
}
```

### Example 5: Remote Config Strategy

```kotlin
class RemoteConfigStrategy(
    private val remoteConfig: RemoteConfigService
) : ErrorMappingStrategy {

    override fun mapSeverity(httpCode: Int?, apiError: ApiError?): ErrorSeverity {
        // Load from remote config
        val severityString = remoteConfig.getString("error_${httpCode}_severity")
        return ErrorSeverity.valueOf(severityString) ?: ErrorSeverity.LOW
    }

    override fun mapAction(httpCode: Int?, apiError: ApiError?): ErrorAction {
        val actionString = remoteConfig.getString("error_${httpCode}_action")
        return ErrorAction.valueOf(actionString) ?: ErrorAction.NONE
    }

    override fun mapMessageKey(httpCode: Int?, apiError: ApiError?): String {
        return remoteConfig.getString("error_${httpCode}_message")
            ?: "error_generic"
    }
}

// Usage
val normalizer = ConfigurableErrorNormalizer(
    RemoteConfigStrategy(get())  // Inject remote config
)
```

### Example 6: A/B Testing Strategy

```kotlin
class ABTestErrorStrategy(
    private val abTest: ABTestService
) : ErrorMappingStrategy {

    private val variantA = BuiltInStrategies.strict()
    private val variantB = BuiltInStrategies.lenient()

    private val selectedStrategy: ErrorMappingStrategy by lazy {
        when (abTest.getVariant("error_handling")) {
            "strict" -> variantA
            "lenient" -> variantB
            else -> BuiltInStrategies.standard()
        }
    }

    override fun mapSeverity(httpCode: Int?, apiError: ApiError?): ErrorSeverity {
        return selectedStrategy.mapSeverity(httpCode, apiError)
    }

    override fun mapAction(httpCode: Int?, apiError: ApiError?): ErrorAction {
        return selectedStrategy.mapAction(httpCode, apiError)
    }

    override fun mapMessageKey(httpCode: Int?, apiError: ApiError?): String {
        return selectedStrategy.mapMessageKey(httpCode, apiError)
    }
}
```

## Advanced Usage

### Priority-Based Rules

Rules are evaluated in priority order (highest first):

```kotlin
val strategy = RuleBasedStrategy.create {
    // High priority - check first
    rule {
        whenExactly(401)
        severity(ErrorSeverity.CRITICAL)
        action(ErrorAction.LOGOUT)
        message("error_auth")
        priority(100)  // Checked first
    }

    // Medium priority
    rule {
        whenInRange(400..499)
        severity(ErrorSeverity.MEDIUM)
        action(ErrorAction.NONE)
        message("error_client")
        priority(50)  // Checked after 401
    }

    // Low priority - fallback
    rule {
        whenCode { true }  // Match everything
        severity(ErrorSeverity.LOW)
        action(ErrorAction.NONE)
        message("error_generic")
        priority(0)  // Checked last
    }
}
```

### Complex Conditions

```kotlin
val strategy = RuleBasedStrategy.create {
    // Custom condition logic
    rule {
        whenCode { code ->
            // Match specific codes OR null
            code == 401 || code == 403 || code == null
        }
        severity(ErrorSeverity.CRITICAL)
        action(ErrorAction.LOGOUT)
        message("error_auth_or_network")
    }

    // Multiple ranges
    rule {
        whenCode { code ->
            code != null && (code in 400..499 || code in 500..599)
        }
        severity(ErrorSeverity.HIGH)
        action(ErrorAction.NONE)
        message("error_http")
    }
}
```

### Combining Strategies

```kotlin
class HybridStrategy(
    private val primaryStrategy: ErrorMappingStrategy,
    private val fallbackStrategy: ErrorMappingStrategy
) : ErrorMappingStrategy {

    override fun mapSeverity(httpCode: Int?, apiError: ApiError?): ErrorSeverity {
        // Try primary first
        val severity = primaryStrategy.mapSeverity(httpCode, apiError)

        // If low severity, try fallback
        return if (severity == ErrorSeverity.LOW) {
            fallbackStrategy.mapSeverity(httpCode, apiError)
        } else {
            severity
        }
    }

    // Similar for action and messageKey...
}
```

## Migration Guide

### From BaseErrorNormalizer

**Before:**
```kotlin
single<ErrorNormalizer> { BaseErrorNormalizer() }
```

**After:**
```kotlin
single<ErrorNormalizer> {
    ConfigurableErrorNormalizer.standard()  // Same behavior
}
```

### From Custom ErrorNormalizer

**Before:**
```kotlin
class MyErrorNormalizer : BaseErrorNormalizer() {
    override fun inferSeverityFromHttpCode(code: Int): ErrorSeverity {
        return when (code) {
            401 -> ErrorSeverity.HIGH  // Custom mapping
            else -> super.inferSeverityFromHttpCode(code)
        }
    }
}
```

**After:**
```kotlin
val customStrategy = RuleBasedStrategy.create {
    rule {
        whenExactly(401)
        severity(ErrorSeverity.HIGH)  // Custom mapping
        action(ErrorAction.LOGOUT)
        message("error_auth")
    }
    // Add other rules from standard strategy
    // Or extend BuiltInStrategies.standard()
}

val normalizer = ConfigurableErrorNormalizer(customStrategy)
```

## Testing

```kotlin
@Test
fun `test custom error strategy`() {
    val strategy = RuleBasedStrategy.create {
        rule {
            whenExactly(401)
            severity(ErrorSeverity.CRITICAL)
            action(ErrorAction.LOGOUT)
            message("error_auth")
        }
    }

    val normalizer = ConfigurableErrorNormalizer(strategy)

    val result = normalizer.normalize(401, null)

    assertEquals(ErrorSeverity.CRITICAL, result.severity)
    assertEquals(ErrorAction.LOGOUT, result.action)
    assertEquals("error_auth", result.messageKey)
}
```

## Best Practices

1. **Choose Strategy Based on App Type**
   - Financial/Medical → Strict
   - Social/Content → Lenient
   - E-commerce → Ecommerce
   - Offline-first → RetryFocused

2. **Define Clear Priorities**
   - Auth errors: 100+
   - Critical business logic: 90-99
   - Standard errors: 50-89
   - Fallback: 0

3. **Document Your Rules**
   - Use `describe()` to explain rules
   - Add comments for complex conditions

4. **Test Your Strategy**
   - Unit test each rule
   - Integration test with real errors

5. **Consider Remote Config**
   - A/B test error handling
   - Adjust severity based on analytics
   - Quick fixes without app update

## Summary

✅ **Flexible** - Define any rules you need
✅ **Built-in Strategies** - 5 ready-to-use strategies
✅ **Type-Safe** - Compile-time rule validation
✅ **Testable** - Easy to unit test
✅ **Backward Compatible** - Standard strategy = BaseErrorNormalizer
✅ **Extensible** - Create custom strategies easily

No more hardcoded error mapping! 🎉

---

**Created:** Research Phase-02-11
**Version:** 1.0.0
