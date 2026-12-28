package com.kmp.base.core.network.transformer

import com.kmp.base.core.logger.catching
import io.ktor.http.isSuccess
import com.kmp.base.core.error.model.ApiError
import kotlinx.serialization.Serializable
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.util.reflect.TypeInfo
import com.kmp.base.core.network.DataPayloadMissingException
import com.kmp.base.core.network.model.ApiResponse
import com.kmp.base.core.network.NetworkResult
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/**
 * Standard REST API transformer for ApiResponse<T> format.
 */
class StandardRestTransformer(
    private val json: Json = Json { ignoreUnknownKeys = true }
) : ResponseTransformer {
    @Suppress("ReturnCount")
    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> {
        val status = response.status.value
        return catching {
            val bodyText = response.bodyAsText()
            // The status decides success. A 500 whose body is `{}` or an unrelated object would
            // otherwise decode into an empty ApiResponse and report a Unit call as successful.
            if (response.status.isSuccess()) {
                decode<T>(bodyText, typeInfo, status)
            } else {
                NetworkResult.Error(code = status, apiError = parseError(bodyText))
            }
        }.getOrElse { NetworkResult.Error(code = status, exception = it as? Exception) }
    }

    /** `typeInfo` describes ApiResponse<T>; an endpoint that returns nothing has T = Unit. */
    @Suppress("UNCHECKED_CAST")
    private fun <T> decode(
        bodyText: String,
        typeInfo: TypeInfo,
        status: Int,
    ): NetworkResult<T> {
        val type = requireNotNull(typeInfo.kotlinType) { "The ApiResponse<T> type is needed" }
        val dataType = type.arguments.firstOrNull()?.type
        val expectsNothing = dataType?.classifier == Unit::class
        if (expectsNothing && bodyText.isBlank()) return NetworkResult.Success(Unit as T)

        val serializer = json.serializersModule.serializer(type)
        val body = json.decodeFromString(serializer, bodyText) as ApiResponse<T>
        return when {
            body.error != null -> NetworkResult.Error(code = status, apiError = body.error)
            expectsNothing -> NetworkResult.Success(Unit as T)
            body.data == null -> NetworkResult.Error(code = status, exception = DataPayloadMissingException(status))
            else -> NetworkResult.Success(body.data)
        }
    }

    /** Null when the body is not an error of ours, e.g. a proxy's HTML page. */
    private fun parseError(bodyText: String): ApiError? {
        val envelope = catching { json.decodeFromString(ErrorEnvelope.serializer(), bodyText) }
        return envelope.getOrNull()?.error
    }

    @Serializable
    private data class ErrorEnvelope(
        val error: ApiError? = null
    )

    override fun canHandle(response: HttpResponse): Boolean {
        val type = response.contentType()
        return type?.match(ContentType.Application.Json) == true
    }
}
