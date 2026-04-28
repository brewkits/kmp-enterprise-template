package com.kmp.base.core.network.transformer

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes

/**
 * Template for implementing custom response transformers.
 *
 * Use this as a base class for your custom API formats.
 *
 * Example 1: Legacy API with status/message/data structure
 * ```kotlin
 * class LegacyApiTransformer : CustomTransformer() {
 *     @Serializable
 *     data class LegacyResponse<T>(
 *         val status: String,
 *         val message: String,
 *         val result: T?
 *     )
 *
 *     override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
 *         val legacy = response.body<LegacyResponse<T>>()
 *         return if (legacy.status == "success") {
 *             NetworkResult.Success(legacy.result)
 *         } else {
 *             NetworkResult.Error(
 *                 code = response.status.value,
 *                 apiError = ApiError(
 *                     code = legacy.status,
 *                     messageKey = legacy.message
 *                 )
 *             )
 *         }
 *     }
 * }
 * ```
 *
 * Example 2: gRPC/Protobuf
 * ```kotlin
 * class ProtobufTransformer : CustomTransformer() {
 *     override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
 *         val bytes = response.readBytes()
 *         val data = MyProtoMessage.parseFrom(bytes)
 *         return NetworkResult.Success(data as T)
 *     }
 *
 *     override fun canHandle(response: HttpResponse): Boolean {
 *         return response.contentType()?.match(ContentType("application", "protobuf")) == true
 *     }
 * }
 * ```
 *
 * Example 3: Plain text/HTML scraping
 * ```kotlin
 * class HtmlTransformer : CustomTransformer() {
 *     override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
 *         val html = response.bodyAsText()
 *         val parsed = parseHtml(html)
 *         return NetworkResult.Success(parsed as T)
 *     }
 * }
 * ```
 */
abstract class CustomTransformer : ResponseTransformer {
    /**
     * Helper method to get response body as text.
     * Useful for custom parsing logic.
     */
    protected suspend fun HttpResponse.textContent(): String {
        return bodyAsText()
    }

    /**
     * Helper method to get response body as bytes.
     * Useful for binary formats like Protobuf.
     */
    protected suspend fun HttpResponse.binaryContent(): ByteArray {
        return readRawBytes()
    }
}
