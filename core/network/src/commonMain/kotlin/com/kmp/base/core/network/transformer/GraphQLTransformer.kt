package com.kmp.base.core.network.transformer

import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.util.reflect.TypeInfo
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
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

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * [typeInfo] describes `ApiResponse<T>`, as the data source passes it. `T` is erased here, so
     * `data` is read as raw JSON first and then decoded with the serializer for that type.
     */
    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> =
        try {
            val body = response.body<GraphQLResponse<JsonElement>>()
            val firstError = body.errors?.firstOrNull()

            if (firstError != null) {
                NetworkResult.Error(code = response.status.value, exception = null, apiError = firstError.toApiError())
            } else {
                NetworkResult.Success(body.data?.let { decode<T>(it, typeInfo) })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e,
                apiError = null
            )
        }

    @Suppress("UNCHECKED_CAST")
    private fun <T> decode(
        data: JsonElement,
        typeInfo: TypeInfo
    ): T {
        val dataType = requireNotNull(
            typeInfo.kotlinType
                ?.arguments
                ?.firstOrNull()
                ?.type
        ) {
            "GraphQLTransformer needs the ApiResponse<T> type"
        }
        return json.decodeFromJsonElement(serializer(dataType), data) as T
    }

    private fun GraphQLError.toApiError(): ApiError {
        val errorCode = extensions
            ?.get("code")
            ?.toString()
            ?.trim('"') ?: "GRAPHQL_ERROR"
        return ApiError(
            code = errorCode,
            messageKey = message,
            severity = ErrorSeverity.MEDIUM,
            action = ErrorAction.NONE,
            actionData = path?.joinToString(".") ?: "unknown"
        )
    }

    override fun canHandle(response: HttpResponse): Boolean {
        // GraphQL typically uses application/json but can be detected by structure
        return response.contentType()?.match(ContentType.Application.Json) == true
    }
}
