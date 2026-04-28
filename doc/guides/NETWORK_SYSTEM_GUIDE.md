# Network System Guide

Comprehensive guide for the networking layer based on Ktor 3.0+.

## 1. NetworkClient Configuration
The `NetworkClient` is the engine of our data layer. It handles:
- **Authentication**: Automatic Bearer token injection and refresh logic.
- **SSL Pinning**: Environment-based certificate validation for Banking-grade security.
- **Logging**: `SanitizedLogger` to prevent leaking PII/Secrets in logs.

## 2. BaseRemoteDataSource
All remote data sources should inherit from `BaseRemoteDataSource`.

```kotlin
class UserRemoteDataSource(
    client: NetworkClient,
    normalizer: ErrorNormalizer
) : BaseRemoteDataSource(client, normalizer) {
    
    suspend fun getUser() = get<UserResponse>("v1/user/profile")
}
```

## 3. Response Transformers
We use a **Chain of Responsibility** pattern for transforming HTTP responses.

### Default Transformers:
- **`StandardRestTransformer`**: Handles standard JSON responses.
- **`PaginatedResponseTransformer`**: Automatically parses metadata for list-based APIs.

To add a new transformer, implement `ResponseTransformer` and register it in the `NetworkClient`.

## 4. Environment Management
Use the `Environment` data class to switch between `DEV`, `STAGING`, and `PRODUCTION`. This controls:
- Base URLs.
- Logging levels.
- SSL Pins.
