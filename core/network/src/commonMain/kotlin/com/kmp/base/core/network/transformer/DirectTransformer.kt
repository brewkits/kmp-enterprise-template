package com.kmp.base.core.network.transformer

import com.kmp.base.core.logger.catching
import io.ktor.http.isSuccess
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.util.reflect.TypeInfo
import com.kmp.base.core.network.NetworkResult

/**
 * Direct/Raw transformer for APIs that return data directly without wrapper.
 *
 * Expects response structure:
 * ```json
 * {
 *   "id": 1,
 *   "name": "John",
 *   "email": "john@example.com"
 * }
 * ```
 *
 * Or array:
 * ```json
 * [
 *   { "id": 1, "name": "John" },
 *   { "id": 2, "name": "Jane" }
 * ]
 * ```
 *
 * Use this for:
 * - Third-party APIs without standard wrapper
 * - Microservices with direct responses
 * - Simple REST APIs
 *
 * Now properly implements ResponseTransformer without special handling,
 * using TypeInfo for dynamic deserialization.
 */
class DirectTransformer : ResponseTransformer {
    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> {
        if (!response.status.isSuccess()) {
            return NetworkResult.Error(code = response.status.value, exception = null, apiError = null)
        }
        return catching { NetworkResult.Success(response.body<T>(typeInfo)) }
            .getOrElse { NetworkResult.Error(code = response.status.value, exception = it as? Exception) }
    }

    override fun canHandle(response: HttpResponse): Boolean {
        // Can handle any content type, but should be explicitly chosen
        return true
    }
}
