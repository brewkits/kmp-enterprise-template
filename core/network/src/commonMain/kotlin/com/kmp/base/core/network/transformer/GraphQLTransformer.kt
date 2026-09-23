package com.kmp.base.core.network.transformer

import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.util.reflect.TypeInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity
import com.kmp.base.core.network.NetworkResult

/**
 * GraphQL API transformer.
 *
 * Expects response structure:
 * ```json
 * {
 *   "data": {
 *     "user": {
 *       "id": 1,
 *       "name": "John"
 *     }
 *   },
 *   "errors": [
 *     {
 *       "message": "Field error",
 *       "path": ["user", "email"],
 *       "extensions": {
 *         "code": "VALIDATION_ERROR"
 *       }
 *     }
 *   ]
 * }
 * ```
 *
 * Note: For GraphQL, you typically need to extract the specific query data.
 * Use with a custom extractor or map the data field to your expected type.
 *
 * Note on TypeInfo usage: Similar to StandardRestTransformer, we rely on
 * Ktor's content negotiation for GraphQLResponse<T> deserialization.
 */
class GraphQLTransformer : ResponseTransformer {
    @Serializable
    data class GraphQLResponse<T>(
        val data: T? = null,
        val errors: List<GraphQLError>? = null
    )

    @Serializable
    data class GraphQLError(
        val message: String,
        val path: List<String>? = null,
        val extensions: Map<String, JsonElement>? = null
    )

    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> =
        try {
            // Ktor's body<T>() relies on content negotiation and type inference
            val graphQLResponse = response.body<GraphQLResponse<T>>()

            // Check for GraphQL errors
            if (!graphQLResponse.errors.isNullOrEmpty()) {
                val firstError = graphQLResponse.errors.first()
                val errorCode = firstError.extensions
                    ?.get("code")
                    ?.toString()
                    ?.trim('"') ?: "GRAPHQL_ERROR"

                val apiError = ApiError(
                    code = errorCode,
                    messageKey = firstError.message,
                    severity = ErrorSeverity.MEDIUM,
                    action = ErrorAction.NONE,
                    actionData = firstError.path?.joinToString(".") ?: "unknown"
                )

                NetworkResult.Error(
                    code = response.status.value,
                    exception = null,
                    apiError = apiError
                )
            } else {
                NetworkResult.Success(graphQLResponse.data)
            }
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e,
                apiError = null
            )
        }

    override fun canHandle(response: HttpResponse): Boolean {
        // GraphQL typically uses application/json but can be detected by structure
        return response.contentType()?.match(ContentType.Application.Json) == true
    }
}
