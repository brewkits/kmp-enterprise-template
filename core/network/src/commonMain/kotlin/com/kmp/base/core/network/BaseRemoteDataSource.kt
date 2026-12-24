package com.kmp.base.core.network

import io.ktor.client.statement.HttpResponse
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.util.reflect.TypeInfo
import io.ktor.util.reflect.typeInfo
import kotlin.time.Clock
import com.kmp.base.core.network.transformer.StandardRestTransformer
import com.kmp.base.core.network.transformer.ResponseTransformer
import com.kmp.base.core.network.transformer.DirectTransformer
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.model.ApiResponse
import com.kmp.base.core.logger.AppLogger
import io.ktor.client.plugins.onUpload
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.forms.formData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.core.Input
import kotlinx.coroutines.CancellationException

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.withLock
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.core.network.resilience.CircuitOpenException

abstract class BaseRemoteDataSource(
    val networkClient: NetworkClient,
    val errorNormalizer: ErrorNormalizer,
    val responseTransformer: ResponseTransformer = StandardRestTransformer(),
    /**
     * Optional circuit breaker shared across all calls from this data source.
     *
     * When provided, every [safeApiCall] and [safeRawApiCall] is wrapped in the breaker.
     * If the breaker is OPEN, the call is rejected immediately with a [NetworkResult.Error]
     * instead of hitting the network — preventing cascading failures and server overload
     * during an outage.
     *
     * Pass `null` (default) to disable — appropriate for non-critical or read-only endpoints.
     * For critical endpoints (auth, payment), inject a named [CircuitBreaker] via Koin.
     *
     * Example:
     * ```kotlin
     * class LoginRemoteDataSource(
     *     networkClient: NetworkClient,
     *     errorNormalizer: ErrorNormalizer,
     * ) : BaseRemoteDataSource(
     *     networkClient, errorNormalizer,
     *     circuitBreaker = CircuitBreaker(name = "login", failureThreshold = 3)
     * )
     * ```
     */
    val circuitBreaker: CircuitBreaker? = null,
) {
    fun io.ktor.client.request.HttpRequestBuilder.applyParams(params: Map<String, String>?) {
        url { params?.forEach { (k, v) -> parameters.append(k, v) } }
    }

    // ─── Internal backend (ApiResponse<T> wrapper) ───────────────────────────

    suspend inline fun <reified T> get(
        path: String,
        params: Map<String, String>? = null
    ): NetworkResult<T> =
        safeApiCall("GET", path) {
            networkClient.client.get(path) { applyParams(params) }
        }

    /**
     * @param headers extra request headers. For a duplicate-sensitive operation pass an
     *   `X-Idempotency-Key` created once per logical operation and reused on every retry of it;
     *   otherwise the client generates a fresh key per request.
     */
    suspend inline fun <reified T> post(
        path: String,
        body: Any? = null,
        params: Map<String, String>? = null,
        headers: Map<String, String> = emptyMap()
    ): NetworkResult<T> =
        safeApiCall("POST", path) {
            networkClient.client.post(path) {
                applyParams(params)
                headers.forEach { (name, value) -> header(name, value) }
                setBody(body)
                contentType(ContentType.Application.Json)
            }
        }

    suspend inline fun <reified T> patch(
        path: String,
        body: Any? = null,
        params: Map<String, String>? = null
    ): NetworkResult<T> =
        safeApiCall("PATCH", path) {
            networkClient.client.patch(path) {
                applyParams(params)
                setBody(body)
                contentType(ContentType.Application.Json)
            }
        }

    suspend inline fun <reified T> put(
        path: String,
        body: Any? = null,
        params: Map<String, String>? = null
    ): NetworkResult<T> =
        safeApiCall("PUT", path) {
            networkClient.client.put(path) {
                applyParams(params)
                setBody(body)
                contentType(ContentType.Application.Json)
            }
        }

    /**
     * Uploads a small file (images, documents) as multipart form data.
     *
     * **Memory warning:** the entire [fileBytes] array must fit in RAM. For images, always
     * compress/resize before calling this method (see `ImageResizer`). Videos or any file
     * that may exceed [MAX_UPLOAD_BYTES] must use [postMultipartStreaming] instead.
     *
     * @throws FileTooLargeException if [fileBytes] exceeds [MAX_UPLOAD_BYTES] (currently 10 MB).
     */
    suspend inline fun <reified T> postMultipart(
        path: String,
        fileName: String,
        fileBytes: ByteArray,
        crossinline onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): NetworkResult<T> {
        if (fileBytes.size > MAX_UPLOAD_BYTES) {
            return NetworkResult.Error(
                code = null,
                exception = FileTooLargeException(
                    sizeBytes = fileBytes.size.toLong(),
                    limitBytes = MAX_UPLOAD_BYTES.toLong()
                ),
                message = "file_too_large",
                apiError = null
            )
        }
        return safeApiCall("POST (Multipart)", path) {
            networkClient.client.submitFormWithBinaryData(
                url = path,
                formData = formData {
                    append(
                        "file",
                        fileBytes,
                        Headers.build {
                            append(HttpHeaders.ContentDisposition, "filename=\"${contentDispositionSafe(fileName)}\"")
                        }
                    )
                }
            ) {
                onUpload { bytesSentTotal, contentLength ->
                    onProgress(bytesSentTotal, contentLength ?: 0L)
                }
            }
        }
    }

    /**
     * Uploads large files without loading them fully into RAM.
     *
     * The [producer] lambda is called lazily by Ktor when the request body is being
     * written, so only a small chunk of the file resides in memory at a time. Use this
     * for videos or any file that would exceed [MAX_UPLOAD_BYTES].
     *
     * @param fileSize total byte length of the file (required for `Content-Length` header
     *                 and upload progress calculation). Pass -1 if unknown.
     * @param producer returns a fresh [io.ktor.utils.io.core.Input] each time it is called.
     *                 On Android, obtain via `FileInputStream(file).asInput()`.
     *                 On iOS, obtain via `NSFileHandle.fileHandleForReadingAtPath()` → CInterop bridge.
     */
    suspend inline fun <reified T> postMultipartStreaming(
        path: String,
        fileName: String,
        fileSize: Long,
        noinline producer: () -> Input,
        crossinline onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): NetworkResult<T> =
        safeApiCall("POST (Multipart/Stream)", path) {
            networkClient.client.submitFormWithBinaryData(
                url = path,
                formData = formData {
                    appendInput(
                        key = "file",
                        headers = Headers.build {
                            append(HttpHeaders.ContentDisposition, "filename=\"${contentDispositionSafe(fileName)}\"")
                        },
                        size = fileSize,
                        block = producer
                    )
                }
            ) {
                onUpload { bytesSentTotal, contentLength ->
                    onProgress(bytesSentTotal, contentLength ?: 0L)
                }
            }
        }

    // ─── Request deduplication ───────────────────────────────────────────────

    /**
     * In-flight request registry. Keyed by a caller-defined string (e.g. `"GET /markets"`).
     *
     * If two callers request the same key while a request is already in flight, they both
     * await the SAME [Deferred] — one HTTP call, two results. The entry is removed once the
     * Deferred completes (success or error), so subsequent calls start fresh.
     *
     * Thread safety: mutations are synchronized using a Mutex — safe on both Android and iOS.
     * The map is never iterated while locked, so there is no deadlock risk.
     */
    private val inFlightRequestsMutex = kotlinx.coroutines.sync.Mutex()

    // A shared request belongs to no single caller: started in a caller's scope, cancelling that
    // caller also failed everyone else waiting for the same response.
    private val inFlightScope =
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Default)
    private val inFlightRequests = mutableMapOf<String, Deferred<NetworkResult<*>>>()

    /**
     * Deduplicates identical in-flight GET requests.
     *
     * Usage (in a concrete DataSource):
     * ```kotlin
     * suspend fun fetchMarkets(): NetworkResult<List<MarketItem>> =
     *     deduplicatedGet("GET /api/markets") { get("/api/markets") }
     * ```
     *
     * Only safe for idempotent calls (GET, HEAD). Never deduplicate POST/PUT/DELETE.
     *
     * Thread safety: the check-and-register is atomic inside a single withLock block.
     * CoroutineStart.LAZY ensures call() never executes while the lock is held — no deadlock.
     */
    @Suppress("UNCHECKED_CAST")
    protected suspend fun <T> deduplicatedGet(
        key: String,
        call: suspend () -> NetworkResult<T>,
    ): NetworkResult<T> {
        val deferred: Deferred<NetworkResult<T>> = inFlightRequestsMutex.withLock {
            @Suppress("UNCHECKED_CAST")
            (inFlightRequests[key] as? Deferred<NetworkResult<T>>)
                ?: inFlightScope
                    .async {
                        try {
                            call()
                        } finally {
                            inFlightRequestsMutex.withLock { inFlightRequests.remove(key) }
                        }
                    }.also { inFlightRequests[key] = it }
        }
        return deferred.await()
    }

    companion object {
        /** Maximum file size accepted by [postMultipart]. Larger files must use [postMultipartStreaming]. */
        const val MAX_UPLOAD_BYTES = 10 * 1024 * 1024 // 10 MB
        private const val SERVER_ERROR = 500
        private const val DEL = 0x7F

        private fun Char.isUnsafeInQuotedHeader(): Boolean = this == '"' || this == '\\' || this < ' ' || code == DEL

        /**
         * The file name is usually user-controlled (picked from the device). A quote, backslash,
         * CR or LF in it would end the quoted value or the header line and let the name inject
         * extra multipart headers. Replace them, and keep only the last path segment.
         */
        fun contentDispositionSafe(fileName: String): String =
            fileName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .map { if (it.isUnsafeInQuotedHeader()) '_' else it }
                .joinToString("")
                .ifBlank { "file" }
    }

    /**
     * For internal backend APIs: passes typeInfo<ApiResponse<T>>() to the configured
     * responseTransformer (default: StandardRestTransformer).
     */
    suspend inline fun <reified T> safeApiCall(
        method: String,
        path: String,
        noinline apiCall: suspend () -> HttpResponse
    ): NetworkResult<T> =
        safeApiCallInternal(
            method = method,
            path = path,
            responseTypeInfo = typeInfo<ApiResponse<T>>(),
            transformer = responseTransformer,
            apiCall = apiCall
        )

    // ─── Raw / 3rd-party API (no ApiResponse wrapper) ────────────────────────

    /**
     * For 3rd-party APIs (Firebase, Stripe, Maps, etc.) that return raw JSON
     * without an ApiResponse wrapper. Deserializes the response directly as T.
     *
     * Using [safeApiCall] for these APIs would throw SerializationException because
     * it expects the backend's ApiResponse envelope.
     *
     * Example:
     * ```kotlin
     * // Firebase Realtime Database returns {"userId": "abc", "email": "…"} directly
     * val result: NetworkResult<UserProfile> = getRaw("/users/me.json")
     * ```
     */
    suspend inline fun <reified T> getRaw(
        path: String,
        params: Map<String, String>? = null
    ): NetworkResult<T> =
        safeRawApiCall("GET", path) {
            networkClient.client.get(path) { applyParams(params) }
        }

    suspend inline fun <reified T> postRaw(
        path: String,
        body: Any? = null,
        params: Map<String, String>? = null
    ): NetworkResult<T> =
        safeRawApiCall("POST", path) {
            networkClient.client.post(path) {
                applyParams(params)
                setBody(body)
                contentType(ContentType.Application.Json)
            }
        }

    suspend inline fun <reified T> putRaw(
        path: String,
        body: Any? = null,
        params: Map<String, String>? = null
    ): NetworkResult<T> =
        safeRawApiCall("PUT", path) {
            networkClient.client.put(path) {
                applyParams(params)
                setBody(body)
                contentType(ContentType.Application.Json)
            }
        }

    suspend inline fun <reified T> patchRaw(
        path: String,
        body: Any? = null,
        params: Map<String, String>? = null
    ): NetworkResult<T> =
        safeRawApiCall("PATCH", path) {
            networkClient.client.patch(path) {
                applyParams(params)
                setBody(body)
                contentType(ContentType.Application.Json)
            }
        }

    /**
     * Raw API call: passes typeInfo<T>() directly to DirectTransformer.
     * The response body is deserialized as T with no ApiResponse unwrapping.
     */
    suspend inline fun <reified T> safeRawApiCall(
        method: String,
        path: String,
        noinline apiCall: suspend () -> HttpResponse
    ): NetworkResult<T> =
        safeApiCallInternal(
            method = method,
            path = path,
            responseTypeInfo = typeInfo<T>(),
            transformer = DirectTransformer(),
            apiCall = apiCall
        )

    // ─── Core implementation ──────────────────────────────────────────────────

    /**
     * Non-inline core that handles timing, error normalization, and CancellationException.
     * Inline wrappers above capture the correct TypeInfo at their call sites and pass it here.
     */
    suspend fun <T> safeApiCallInternal(
        method: String,
        path: String,
        responseTypeInfo: TypeInfo,
        transformer: ResponseTransformer,
        apiCall: suspend () -> HttpResponse
    ): NetworkResult<T> {
        val isDebug = networkClient.getEnvironment().flavor != AppFlavor.PRODUCTION
        val startTime = if (isDebug) Clock.System.now() else null

        if (circuitBreaker != null && circuitBreaker.currentState() == com.kmp.base.core.network.resilience.CircuitBreaker.State.OPEN) {
            val error = CircuitOpenException("Circuit [${circuitBreaker.name}] is OPEN — $method $path rejected")
            val normalizedError = errorNormalizer.normalize(503, null, error)
            return NetworkResult.Error(code = 503, exception = error, message = normalizedError.messageKey, apiError = normalizedError)
        }

        return try {
            val response = if (circuitBreaker != null) {
                // Ktor returns a 5xx as an ordinary response, so it has to be named as a failure.
                circuitBreaker.execute(isFailure = { it.status.value >= SERVER_ERROR }) { apiCall() }
            } else {
                apiCall()
            }

            if (isDebug && startTime != null) {
                val ms = Clock.System.now().toEpochMilliseconds() - startTime.toEpochMilliseconds()
                AppLogger.d("Performance", "[$method] $path took ${ms}ms | Status: ${response.status.value}")
            }

            val result = try {
                withContext(Dispatchers.Default) {
                    transformer.transform<T>(response, responseTypeInfo)
                }
            } catch (e: Exception) {
                val normalizedError = errorNormalizer.normalize(response.status.value, null, e)
                NetworkResult.Error(
                    code = response.status.value,
                    exception = e,
                    message = normalizedError.messageKey,
                    apiError = normalizedError
                )
            }

            if (result is NetworkResult.Error) {
                val normalizedError = errorNormalizer.normalize(result.code, result.apiError, result.exception)
                NetworkResult.Error(
                    code = result.code,
                    exception = result.exception,
                    message = normalizedError.messageKey,
                    apiError = normalizedError
                )
            } else {
                result
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e

            val ms = startTime?.let { Clock.System.now().toEpochMilliseconds() - it.toEpochMilliseconds() } ?: 0

            // Log connectivity failures at WARN (not ERROR) — going offline is not a bug.
            if (e is NoConnectivityException) {
                AppLogger.w("NetworkClient", "[$method] $path skipped — device is offline")
            } else {
                AppLogger.e("Performance", "[$method] $path FAILED after ${ms}ms", e)
            }

            val normalizedError = errorNormalizer.normalize(null, null, e)
            NetworkResult.Error(
                code = null,
                exception = e,
                message = normalizedError.messageKey,
                apiError = normalizedError
            )
        }
    }
}
