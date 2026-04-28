# Error Handling System Guide

This guide covers the centralized error handling architecture in `kmp_base`.

## 1. Architecture Overview
Our system uses a **Normalization Pattern** to transform raw exceptions (Ktor, Database, IO) into predictable `ApiError` objects.

### Core Components:
- **`ApiError`**: The common model carrying `messageKey`, `code`, and `severity`.
- **`ErrorNormalizer`**: Interface for converting `Throwable` to `ApiError`.
- **`ConfigurableErrorNormalizer`**: The production implementation that uses a dynamic mapping strategy.

## 2. Global Error Mapping
Errors are mapped based on keys defined in the backend or local system.

### Common Message Keys:
- `network_error`: General connectivity issues.
- `server_error`: 500 range status codes.
- `unauthorized`: 401/403 status codes.
- `not_found`: 404 status codes.

## 3. Implementation in ViewModel
Always use the `onError` extension on `DataResult`.

```kotlin
repository.login(request).collect { result ->
    result.onSuccess {
        // Handle success
    }.onError { apiError ->
        // ApiError contains normalized data
        dispatch(UiAction.ShowError(apiError))
    }
}
```

## 4. UI Layer Handling
The UI should observe the `UiAction.ShowError` and display a localized message or a bottom sheet based on the `ErrorSeverity`.
