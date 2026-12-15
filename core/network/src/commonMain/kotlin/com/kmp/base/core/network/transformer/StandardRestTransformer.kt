package com.kmp.base.core.network.transformer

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
        return try {
            val bodyText = response.bodyAsText()

            // The status decides success. A 500 whose body is `{}` or an unrelated object would
            // otherwise decode into an empty ApiResponse and report a Unit call as successful.
            if (!response.status.isSuccess()) {
                return NetworkResult.Error(
                    code = response.status.value,
                    exception = null,
                    apiError = parseError(bodyText)
                )
            }

            // `typeInfo` describes ApiResponse<T>; an endpoint that returns nothing has T = Unit.
            val expectsNothing = typeInfo.kotlinType
                ?.arguments
                ?.firstOrNull()
                ?.type
                ?.classifier == Unit::class
            if (expectsNothing && bodyText.isBlank()) {
                @Suppress("UNCHECKED_CAST")
                return NetworkResult.Success(Unit as T)
            }

            @Suppress("UNCHECKED_CAST")
            val apiResponse = try {
                val serializer = json.serializersModule.serializer(typeInfo.kotlinType!!)
                json.decodeFromString(serializer, bodyText) as ApiResponse<T>
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                // If it fails to parse as ApiResponse, try to read it directly or throw
                throw e
            }

            if (apiResponse.error != null) {
                NetworkResult.Error(
                    code = response.status.value,
                    exception = null,
                    apiError = apiResponse.error
                )
            } else if (expectsNothing) {
                @Suppress("UNCHECKED_CAST")
                NetworkResult.Success(Unit as T)
            } else if (apiResponse.data == null) {
                NetworkResult.Error(
                    code = response.status.value,
                    exception = DataPayloadMissingException(response.status.value),
                    apiError = null
                )
            } else {
                NetworkResult.Success(apiResponse.data)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            NetworkResult.Error(
                code = response.status.value,
                exception = e,
                apiError = null
            )
        }
    }

    private fun parseError(bodyText: String): ApiError? =
        try {
            json.decodeFromString(ErrorEnvelope.serializer(), bodyText).error
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception
        ) {
            null
        }

    @Serializable
    private data class ErrorEnvelope(
        val error: ApiError? = null
    )

    override fun canHandle(response: HttpResponse): Boolean = response.contentType()?.match(ContentType.Application.Json) == true
}
