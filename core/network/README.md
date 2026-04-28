# Core Network Module

## Overview
This module provides a centralized, highly-configurable networking layer built on **Ktor 3.x**. It is designed to handle Alpha requirements like automatic token refreshing, request logging with PII sanitization, and flexible response transformation.

## Key Components

### 1. NetworkClient
The core of the module, supporting advanced configurations:
- **AuthConfig**: Define public vs. private paths for automatic token injection.
- **TimeoutConfig**: Custom timeouts for different operations (Upload/Download/Sync).
- **SanitizedLogger**: Automatically redacts 45+ sensitive fields (passwords, tokens, CVV) from logs.
- **SSL Pinning**: Dynamic certificate pinning support based on the environment.

### 2. BaseRemoteDataSource
Base class for all API services. It wraps Ktor calls in `requestApi` blocks that:
- Map raw HTTP errors to domain-specific `ApiError` via `ErrorNormalizer`.
- Returns a `Flow<DataResult<T>>` for reactive UI integration.

### 3. Response Transformers
Standardized way to handle different API response formats:
- **DirectTransformer**: Directly returns the JSON data as the model.
- **StandardRestTransformer**: Extracts data from a standard `{ data: T, error: ... }` wrapper.
- **GraphQLTransformer**: Specialized handling for GraphQL's `{ data, errors }` structure.
- **XmlTransformer**: For legacy APIs returning XML.

## Usage: Creating a Repository

```kotlin
class UserRepositoryImpl(
    private val remote: UserRemoteDataSource,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : BaseRepository(ioDispatcher), UserRepository {

    override suspend fun login(request: LoginRequest) = requestApi {
        remote.login(request)
    }
}
```

## Mocking & Testing
The module includes a `MockNetworkEngine` to simulate backend responses with realistic latency and error scenarios, perfect for demo modes and UI testing.

## Security Warning
⚠️ **SSL Bypass**: The module contains code to bypass SSL validation for `DEV` environments. **Ensure `AppFlavor.DEV = false` and apply ProGuard rules (in proguard-rules.pro) before release.**
