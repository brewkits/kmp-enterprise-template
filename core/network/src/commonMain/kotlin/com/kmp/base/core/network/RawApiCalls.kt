package com.kmp.base.core.network

import com.kmp.base.core.network.transformer.DirectTransformer
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.util.reflect.typeInfo

@PublishedApi
internal fun HttpRequestBuilder.applyParams(params: Map<String, String>?) {
    url { params?.forEach { (k, v) -> parameters.append(k, v) } }
}

// ─── Raw / 3rd-party API (no ApiResponse wrapper) ────────────────────────

/**
 * For 3rd-party APIs (Firebase, Stripe, Maps, etc.) that return raw JSON
 * without an ApiResponse wrapper. Deserializes the response directly as T.
 *
 * Using [BaseRemoteDataSource.safeApiCall] for these APIs would throw SerializationException because
 * it expects the backend's ApiResponse envelope.
 *
 * Example:
 * ```kotlin
 * // Firebase Realtime Database returns {"userId": "abc", "email": "…"} directly
 * val result: NetworkResult<UserProfile> = getRaw("/users/me.json")
 * ```
 */
suspend inline fun <reified T> BaseRemoteDataSource.getRaw(
    path: String,
    params: Map<String, String>? = null
): NetworkResult<T> =
    safeRawApiCall("GET", path) {
        networkClient.client.get(path) { applyParams(params) }
    }

suspend inline fun <reified T> BaseRemoteDataSource.postRaw(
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

suspend inline fun <reified T> BaseRemoteDataSource.putRaw(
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

suspend inline fun <reified T> BaseRemoteDataSource.patchRaw(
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
suspend inline fun <reified T> BaseRemoteDataSource.safeRawApiCall(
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
