# Response Transformers Guide

## Overview

The `core:network` module now supports flexible response transformation, allowing you to work with different API formats:
- **Standard REST** with `ApiResponse<T>` wrapper (default)
- **GraphQL** with `data`/`errors` structure
- **Direct REST** APIs without wrappers
- **XML** responses
- **gRPC/Protobuf** (custom implementation)
- **Any custom format** you need

## Architecture

```
┌─────────────────┐
│  API Response   │
│  (Any Format)   │
└────────┬────────┘
         │
         ▼
┌─────────────────────┐
│ ResponseTransformer │ ◄── Pluggable strategy
└────────┬────────────┘
         │
         ▼
┌─────────────────┐
│ NetworkResult<T>│ ◄── Unified output
└─────────────────┘
```

## Built-in Transformers

### 1. StandardRestTransformer (Default)

For APIs with standard `ApiResponse<T>` format:

```json
{
  "data": { "id": 1, "name": "John" },
  "error": {
    "code": "ERROR_CODE",
    "messageKey": "error_message",
    "severity": "HIGH"
  }
}
```

**Usage:**
```kotlin
class UserRemoteDataSource : BaseRemoteDataSource() {
    // Uses StandardRestTransformer by default
    suspend fun getUser(id: Int): NetworkResult<User> {
        return get("/users/$id")  // Existing method - no change needed
    }
}
```

### 2. DirectTransformer

For APIs that return data directly without wrapper:

```json
{
  "id": 1,
  "name": "John",
  "email": "john@example.com"
}
```

**Usage:**
```kotlin
class ThirdPartyApiDataSource : BaseRemoteDataSource() {
    override val responseTransformer = DirectTransformer()

    suspend fun getUser(id: Int): NetworkResult<User> {
        return getWithTransformer("/users/$id")
    }
}
```

### 3. GraphQLTransformer

For GraphQL APIs:

```json
{
  "data": {
    "user": {
      "id": 1,
      "name": "John"
    }
  },
  "errors": [
    {
      "message": "Field error",
      "path": ["user", "email"],
      "extensions": { "code": "VALIDATION_ERROR" }
    }
  ]
}
```

**Usage:**
```kotlin
class GraphQLDataSource : BaseRemoteDataSource() {
    override val responseTransformer = GraphQLTransformer()

    @Serializable
    data class UserQuery(val user: User)

    suspend fun getUser(id: Int): NetworkResult<UserQuery> {
        val query = """
            query {
              user(id: $id) {
                id
                name
                email
              }
            }
        """
        return postWithTransformer(
            path = "/graphql",
            body = mapOf("query" to query)
        )
    }
}
```

### 4. XmlTransformer

For XML-based APIs:

```xml
<?xml version="1.0"?>
<response>
  <data>
    <user>
      <id>1</id>
      <name>John</name>
    </user>
  </data>
</response>
```

**Usage:**
```kotlin
class XmlApiDataSource : BaseRemoteDataSource() {
    override val responseTransformer = XmlTransformer()

    suspend fun getUser(id: Int): NetworkResult<String> {
        // Returns raw XML string
        // Override XmlTransformer for custom parsing
        return getWithTransformer("/users/$id.xml")
    }
}
```

## Custom Transformers

### Example 1: Legacy API Format

```kotlin
// Your legacy API format
@Serializable
data class LegacyResponse<T>(
    val status: String,        // "success" or "error"
    val message: String,
    val result: T?
)

// Custom transformer
class LegacyApiTransformer : ResponseTransformer {
    override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
        return try {
            val legacy = response.body<LegacyResponse<T>>()

            if (legacy.status == "success") {
                NetworkResult.Success(legacy.result)
            } else {
                NetworkResult.Error(
                    code = response.status.value,
                    apiError = ApiError(
                        code = legacy.status,
                        messageKey = legacy.message,
                        severity = ErrorSeverity.MEDIUM,
                        action = ErrorAction.SHOW_MESSAGE
                    )
                )
            }
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e
            )
        }
    }

    override fun canHandle(response: HttpResponse): Boolean {
        return response.contentType()?.match(ContentType.Application.Json) == true
    }
}

// Usage
class LegacyDataSource : BaseRemoteDataSource() {
    override val responseTransformer = LegacyApiTransformer()

    suspend fun getUsers(): NetworkResult<List<User>> {
        return getWithTransformer("/api/users")
    }
}
```

### Example 2: gRPC/Protobuf

```kotlin
class ProtobufTransformer : CustomTransformer() {
    override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
        return try {
            val bytes = response.binaryContent()

            // Use your protobuf library
            @Suppress("UNCHECKED_CAST")
            val data = when (T::class) {
                UserProto::class -> UserProto.parseFrom(bytes) as T
                // Add other proto types...
                else -> throw IllegalArgumentException("Unsupported type")
            }

            NetworkResult.Success(data)
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e
            )
        }
    }

    override fun canHandle(response: HttpResponse): Boolean {
        return response.contentType()?.match(
            ContentType("application", "protobuf")
        ) == true
    }
}
```

### Example 3: Multiple Formats in One App

```kotlin
// Standard REST for your backend
class UserRemoteDataSource : BaseRemoteDataSource() {
    // Uses default StandardRestTransformer
    suspend fun getUser(id: Int): NetworkResult<User> {
        return get("/users/$id")
    }
}

// GraphQL for analytics service
class AnalyticsDataSource : BaseRemoteDataSource() {
    override val responseTransformer = GraphQLTransformer()

    suspend fun trackEvent(event: String): NetworkResult<AnalyticsResponse> {
        return postWithTransformer(
            path = "/graphql",
            body = mapOf("query" to "mutation { trackEvent(name: \"$event\") }")
        )
    }
}

// Direct API for third-party service
class ThirdPartyDataSource : BaseRemoteDataSource() {
    override val responseTransformer = DirectTransformer()

    suspend fun fetchData(): NetworkResult<ExternalData> {
        return getWithTransformer("/external/data")
    }
}
```

## Per-Request Transformer Override

You can use different transformers for different requests:

```kotlin
class MixedApiDataSource : BaseRemoteDataSource() {
    // Default transformer
    override val responseTransformer = StandardRestTransformer()

    suspend fun getStandardUser(id: Int): NetworkResult<User> {
        // Uses default StandardRestTransformer
        return getWithTransformer("/users/$id")
    }

    suspend fun getDirectUser(id: Int): NetworkResult<User> {
        // Override for this specific request
        return getWithTransformer(
            path = "/direct/users/$id",
            transformer = DirectTransformer()
        )
    }

    suspend fun graphQLQuery(query: String): NetworkResult<GraphQLData> {
        // Override for this specific request
        return postWithTransformer(
            path = "/graphql",
            body = mapOf("query" to query),
            transformer = GraphQLTransformer()
        )
    }
}
```

## Migration Guide

### Backward Compatibility

Existing code continues to work without changes:

```kotlin
// OLD CODE - Still works!
class UserRemoteDataSource : BaseRemoteDataSource() {
    suspend fun getUser(id: Int): NetworkResult<User> {
        return get("/users/$id")  // ✅ No changes needed
    }

    suspend fun createUser(user: User): NetworkResult<User> {
        return post("/users", user)  // ✅ No changes needed
    }
}
```

### Migrating to Custom Format

```kotlin
// STEP 1: Change parent class transformer
class UserRemoteDataSource : BaseRemoteDataSource() {
    override val responseTransformer = DirectTransformer()

    // STEP 2: Use new transformer methods
    suspend fun getUser(id: Int): NetworkResult<User> {
        return getWithTransformer("/users/$id")
    }

    suspend fun createUser(user: User): NetworkResult<User> {
        return postWithTransformer("/users", user)
    }
}
```

## Content Type Support

Different transformers support different content types:

| Transformer | Content-Type | Format |
|-------------|--------------|--------|
| StandardRestTransformer | application/json | JSON with wrapper |
| DirectTransformer | application/json | Raw JSON |
| GraphQLTransformer | application/json | GraphQL structure |
| XmlTransformer | application/xml, text/xml | XML |
| CustomTransformer | Any | Your custom format |

## Error Handling

All transformers integrate with the existing error handling system:

```kotlin
class MyTransformer : ResponseTransformer {
    override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
        return try {
            val data = parseResponse<T>(response)
            NetworkResult.Success(data)
        } catch (e: Exception) {
            // Return NetworkResult.Error with ApiError
            NetworkResult.Error(
                code = response.status.value,
                exception = e,
                apiError = ApiError(
                    code = "PARSE_ERROR",
                    messageKey = "Failed to parse response",
                    severity = ErrorSeverity.HIGH,
                    action = ErrorAction.SHOW_MESSAGE
                )
            )
        }
    }
}
```

## Best Practices

1. **Use Default for Standard REST**
   ```kotlin
   // If your API uses ApiResponse<T>, don't override transformer
   class MyDataSource : BaseRemoteDataSource() {
       suspend fun getData() = get("/data")  // Uses default
   }
   ```

2. **Override Per DataSource, Not Per Method**
   ```kotlin
   // Good: One transformer per data source
   class GraphQLDataSource : BaseRemoteDataSource() {
       override val responseTransformer = GraphQLTransformer()
   }

   // Avoid: Changing transformer per method
   class BadDataSource : BaseRemoteDataSource() {
       suspend fun method1() = getWithTransformer("/a", DirectTransformer())
       suspend fun method2() = getWithTransformer("/b", GraphQLTransformer())
       // Instead, create separate data sources
   }
   ```

3. **Test Your Custom Transformers**
   ```kotlin
   @Test
   fun `custom transformer handles success`() {
       val response = mockHttpResponse("""{"status":"ok","data":{"id":1}}""")
       val result = MyCustomTransformer().transform<User>(response)
       assertTrue(result is NetworkResult.Success)
   }
   ```

4. **Document Your Format**
   ```kotlin
   /**
    * Transformer for LegacyAPI v1.
    *
    * Expected format:
    * ```json
    * {
    *   "status": "success" | "error",
    *   "message": "...",
    *   "result": { ... }
    * }
    * ```
    */
   class LegacyApiV1Transformer : ResponseTransformer { ... }
   ```

## Testing

```kotlin
class MyTransformerTest {
    @Test
    fun `transforms success response correctly`() = runTest {
        val mockResponse = MockHttpResponse(
            status = HttpStatusCode.OK,
            content = """{"data": {"id": 1, "name": "Test"}}"""
        )

        val transformer = StandardRestTransformer()
        val result = transformer.transform<User>(mockResponse)

        assertTrue(result is NetworkResult.Success)
        assertEquals(1, result.data?.id)
    }

    @Test
    fun `handles error response correctly`() = runTest {
        val mockResponse = MockHttpResponse(
            status = HttpStatusCode.BadRequest,
            content = """{"error": {"code": "INVALID", "messageKey": "Invalid input"}}"""
        )

        val transformer = StandardRestTransformer()
        val result = transformer.transform<User>(mockResponse)

        assertTrue(result is NetworkResult.Error)
        assertEquals("INVALID", result.apiError?.code)
    }
}
```

## Summary

✅ **Backward Compatible** - Existing code works without changes
✅ **Flexible** - Support any API format
✅ **Type-Safe** - Full Kotlin type safety
✅ **Testable** - Easy to unit test transformers
✅ **Extensible** - Create custom transformers easily

Choose the right transformer for your needs:
- **StandardRestTransformer** - Your backend uses `ApiResponse<T>` (default)
- **DirectTransformer** - Third-party APIs without wrappers
- **GraphQLTransformer** - GraphQL services
- **XmlTransformer** - Legacy XML APIs
- **CustomTransformer** - Any other format
