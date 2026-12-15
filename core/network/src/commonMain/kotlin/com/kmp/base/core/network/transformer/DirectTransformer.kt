package com.kmp.base.core.network.transformer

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
        return try {
            // Use Ktor's body() with TypeInfo for dynamic deserialization
            val data = response.body<T>(typeInfo)
            NetworkResult.Success(data)
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e,
                apiError = null
            )
        }
    }

    override fun canHandle(response: HttpResponse): Boolean {
        // Can handle any content type, but should be explicitly chosen
        return true
    }
}
