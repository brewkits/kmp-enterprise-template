package com.kmp.base.core.network.transformer

import io.ktor.client.statement.HttpResponse
import io.ktor.util.reflect.TypeInfo
import com.kmp.base.core.network.NetworkResult

/**
 * Interface for transforming HTTP responses into NetworkResult.
 *
 * This allows supporting different API response formats:
 * - Standard REST with ApiResponse wrapper
 * - GraphQL with data/errors structure
 * - gRPC/Protobuf
 * - XML responses
 * - Raw/Direct responses
 * - Custom backend formats
 *
 * The interface now accepts TypeInfo to support dynamic type deserialization
 * without requiring inline reified methods in the interface.
 *
 * Example usage:
 * ```kotlin
 * // Use GraphQL transformer
 * val transformer = GraphQLTransformer()
 * val result = transformer.transform<UserData>(httpResponse, typeInfo<UserData>())
 *
 * // Use direct transformer (no wrapper)
 * val transformer = DirectTransformer()
 * val result = transformer.transform<User>(httpResponse, typeInfo<User>())
 * ```
 */
interface ResponseTransformer {
    /**
     * Transforms an HTTP response into a typed NetworkResult.
     *
     * @param T The expected data type
     * @param response The raw HTTP response from Ktor
     * @param typeInfo Type information for deserialization (enables dynamic type handling)
     * @return NetworkResult containing either success data or error information
     */
    suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T>

    /**
     * Determines if this transformer can handle the given response.
     * Useful for auto-detection based on content-type or response structure.
     *
     * @param response The HTTP response to check
     * @return true if this transformer can handle the response
     */
    fun canHandle(response: HttpResponse): Boolean = true
}
