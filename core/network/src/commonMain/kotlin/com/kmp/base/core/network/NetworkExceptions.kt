package com.kmp.base.core.network

private const val BYTES_PER_MB = 1024 * 1024

/**
 * Exception thrown by [ConnectivityPlugin] when a request is attempted without an active
 * network connection. Callers receive a typed exception instead of Ktor's cryptic
 * `ConnectException` or `UnknownHostException`.
 */
class NoConnectivityException(
    message: String = "No internet connection. Please check your network settings."
) : Exception(message)

/**
 * Thrown by [BaseRemoteDataSource.postMultipart] when [fileBytes] exceeds [limitBytes].
 * Use [BaseRemoteDataSource.postMultipartStreaming] for large files.
 */
class FileTooLargeException(
    sizeBytes: Long,
    limitBytes: Long,
) : Exception(
        "File size ${sizeBytes / BYTES_PER_MB} MB exceeds the ${limitBytes / BYTES_PER_MB} MB limit. " +
            "Compress the file before uploading or use postMultipartStreaming() for large files."
    )

/**
 * Thrown by [StandardRestTransformer] when the server returns a 2xx response with no `data`
 * field and no `error` field — an ambiguous contract violation that would silently produce
 * a null payload in calling code.
 */
class DataPayloadMissingException(
    httpStatus: Int
) : Exception(
        "Server returned HTTP $httpStatus with an empty data payload and no error field."
    )

/**
 * Thrown during token refresh when the refresh endpoint returns a transient server error
 * (5xx, 408, 429). Distinct from [TokenExpiredException]: the session is still valid,
 * the request should be retried when the network recovers — the user must NOT be logged out.
 */
class TokenRefreshTransientException(
    statusCode: Int
) : Exception(
        "Token refresh failed with transient error ($statusCode). " +
            "Session preserved — original request aborted. Retry when network recovers."
    )
