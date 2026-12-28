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
import com.kmp.base.core.network.transformer.StandardRestTransformer
import com.kmp.base.core.network.transformer.ResponseTransformer
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.model.ApiResponse
import io.ktor.client.plugins.onUpload
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.forms.formData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.core.Input

import com.kmp.base.core.network.resilience.CircuitBreaker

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
    private val inFlight = InFlightRequests()
    private val runner = ApiCallRunner(
        logTiming = networkClient.getEnvironment().flavor != AppFlavor.PRODUCTION,
        errorNormalizer = errorNormalizer,
        circuitBreaker = circuitBreaker,
    )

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
     */
    protected suspend fun <T> deduplicatedGet(
        key: String,
        call: suspend () -> NetworkResult<T>,
    ): NetworkResult<T> = inFlight.share(key, call)

    companion object {
        /** Maximum file size accepted by [postMultipart]. Larger files must use [postMultipartStreaming]. */
        const val MAX_UPLOAD_BYTES = 10 * 1024 * 1024 // 10 MB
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

    /** Not inline: timing, the circuit breaker and error normalization live in [ApiCallRunner]. */
    suspend fun <T> safeApiCallInternal(
        method: String,
        path: String,
        responseTypeInfo: TypeInfo,
        transformer: ResponseTransformer,
        apiCall: suspend () -> HttpResponse
    ): NetworkResult<T> = runner.run(ApiCall(method, path, responseTypeInfo, transformer), apiCall)
}
