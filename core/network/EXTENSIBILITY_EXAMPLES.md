# Extensibility Examples - Universal Response Transformers

## Overview

After refactoring with **TypeInfo Passing**, the ResponseTransformer architecture now supports unlimited extensibility WITHOUT modifying core code. This document demonstrates how to add support for any API format.

## Architecture Achievement

**Before (Architectural Smell):**
```kotlin
// ❌ DirectTransformer threw UnsupportedOperationException
// ❌ BaseRemoteDataSource had special-case handling:
if (transformer is DirectTransformer) {
    // Hack: Special handling
}
```

**After (Clean Architecture - OCP Compliant):**
```kotlin
// ✅ All transformers implement the same interface cleanly
val typeInfo = typeInfo<T>()
transformer.transform<T>(httpResponse, typeInfo)

// ✅ No if/else branching
// ✅ Add new transformers without touching BaseRemoteDataSource
```

## Example 1: Protobuf/gRPC Transformer

Support binary Protobuf responses:

```kotlin
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.readBytes
import io.ktor.util.reflect.TypeInfo
import kotlinx.serialization.protobuf.ProtoBuf
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.transformer.ResponseTransformer

/**
 * Protobuf/gRPC transformer for binary responses.
 *
 * Expects: Binary protobuf data
 * Returns: Deserialized Kotlin object
 */
class ProtobufTransformer : ResponseTransformer {

    private val protoBuf = ProtoBuf {
        encodeDefaults = true
    }

    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> {
        return try {
            val bytes = response.readBytes()

            // Use typeInfo to get the serializer
            val serializer = serializersModule.serializer(typeInfo.type) as KSerializer<T>
            val data = protoBuf.decodeFromByteArray(serializer, bytes)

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
        return response.contentType()?.match(
            ContentType("application", "protobuf")
        ) == true
    }
}
```

**Usage:**
```kotlin
class GrpcDataSource : BaseRemoteDataSource() {
    override val responseTransformer = ProtobufTransformer()
}

// Or per-request:
val result = getWithTransformer<UserProto>(
    path = "/grpc/user/123",
    transformer = ProtobufTransformer()
)
```

## Example 2: Markdown/Plain Text Transformer

Support text-based responses (documentation, markdown, logs):

```kotlin
class MarkdownTransformer : ResponseTransformer {

    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> {
        return try {
            val text = response.bodyAsText()

            // Check expected type from typeInfo
            when (typeInfo.type) {
                String::class -> {
                    NetworkResult.Success(text as T)
                }
                MarkdownDocument::class -> {
                    val parsed = parseMarkdown(text)
                    NetworkResult.Success(parsed as T)
                }
                else -> {
                    NetworkResult.Error(
                        code = 400,
                        exception = IllegalArgumentException(
                            "Unsupported type: ${typeInfo.type}"
                        )
                    )
                }
            }
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e
            )
        }
    }

    override fun canHandle(response: HttpResponse): Boolean {
        val contentType = response.contentType()
        return contentType?.match(ContentType.Text.Markdown) == true ||
               contentType?.match(ContentType.Text.Plain) == true
    }
}
```

## Example 3: Multi-Format Auto-Detection Transformer

Automatically detect and parse multiple formats:

```kotlin
class AutoDetectTransformer : ResponseTransformer {

    private val transformers = listOf(
        DirectTransformer(),
        StandardRestTransformer(),
        GraphQLTransformer(),
        XmlTransformer()
    )

    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> {
        // Find first transformer that can handle this response
        val transformer = transformers.firstOrNull { it.canHandle(response) }
            ?: return NetworkResult.Error(
                code = 415,
                exception = UnsupportedOperationException(
                    "No transformer can handle content-type: ${response.contentType()}"
                )
            )

        return transformer.transform(response, typeInfo)
    }

    override fun canHandle(response: HttpResponse): Boolean = true
}
```

**Usage (detect format automatically):**
```kotlin
class FlexibleDataSource : BaseRemoteDataSource() {
    override val responseTransformer = AutoDetectTransformer()
}

// Works with any API format automatically!
val user = get<User>("/api/user") // JSON REST
val graphql = get<Data>("/graphql") // GraphQL
val xml = get<Config>("/config.xml") // XML
```

## Example 4: Stream/File Download Transformer

Handle large file downloads with streaming:

```kotlin
class FileDownloadTransformer : ResponseTransformer {

    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> {
        return try {
            // Read content as ByteArray
            val bytes = response.readBytes()

            // Check if T is ByteArray or File wrapper
            when (typeInfo.type) {
                ByteArray::class -> {
                    NetworkResult.Success(bytes as T)
                }
                FileDownload::class -> {
                    val fileName = response.headers["Content-Disposition"]
                        ?.substringAfter("filename=")
                        ?.trim('"')
                        ?: "download"

                    val download = FileDownload(
                        fileName = fileName,
                        contentType = response.contentType()?.toString(),
                        size = bytes.size.toLong(),
                        data = bytes
                    )
                    NetworkResult.Success(download as T)
                }
                else -> {
                    NetworkResult.Error(
                        code = 400,
                        exception = IllegalArgumentException(
                            "Unsupported type for file download: ${typeInfo.type}"
                        )
                    )
                }
            }
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e
            )
        }
    }
}

data class FileDownload(
    val fileName: String,
    val contentType: String?,
    val size: Long,
    val data: ByteArray
)
```

## Example 5: Legacy SOAP/XML Transformer

Support old SOAP APIs:

```kotlin
class SoapTransformer : ResponseTransformer {

    @Serializable
    data class SoapEnvelope<T>(
        @SerialName("soap:Body")
        val body: SoapBody<T>
    )

    @Serializable
    data class SoapBody<T>(
        val response: T?,
        val fault: SoapFault? = null
    )

    @Serializable
    data class SoapFault(
        val faultcode: String,
        val faultstring: String
    )

    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> {
        return try {
            val xmlText = response.bodyAsText()

            // Parse SOAP envelope (simplified - use real XML parser)
            val envelope = parseXmlToObject<SoapEnvelope<T>>(xmlText)

            if (envelope.body.fault != null) {
                NetworkResult.Error(
                    code = response.status.value,
                    apiError = ApiError(
                        code = envelope.body.fault.faultcode,
                        messageKey = envelope.body.fault.faultstring
                    )
                )
            } else {
                NetworkResult.Success(envelope.body.response)
            }
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e
            )
        }
    }
}
```

## Example 6: MessagePack Transformer

Binary JSON alternative:

```kotlin
class MessagePackTransformer : ResponseTransformer {

    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> {
        return try {
            val bytes = response.readBytes()

            // Use MessagePack library with typeInfo
            val data = MessagePack.decodeFromByteArray<T>(bytes, typeInfo)

            NetworkResult.Success(data)
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e
            )
        }
    }

    override fun canHandle(response: HttpResponse): Boolean {
        return response.contentType()?.match(
            ContentType("application", "msgpack")
        ) == true
    }
}
```

## Key Benefits Achieved

### 1. Zero Modification to Core
Add new transformers WITHOUT touching:
- `ResponseTransformer` interface ✅
- `BaseRemoteDataSource` ✅
- Any existing code ✅

### 2. Type Safety
TypeInfo enables safe deserialization for any type:
```kotlin
val users: NetworkResult<List<User>> = getWithTransformer(
    path = "/users",
    transformer = ProtobufTransformer()
)
// Compiler knows exact type, no casting needed
```

### 3. Testability
Test transformers in isolation:
```kotlin
@Test
fun testProtobufTransformer() {
    val transformer = ProtobufTransformer()
    val mockResponse = mockHttpResponse(protoBytes)
    val typeInfo = typeInfo<UserProto>()

    val result = transformer.transform<UserProto>(mockResponse, typeInfo)

    assertTrue(result is NetworkResult.Success)
}
```

### 4. Composability
Combine transformers:
```kotlin
class ChainedTransformer(
    private val primary: ResponseTransformer,
    private val fallback: ResponseTransformer
) : ResponseTransformer {
    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> {
        val result = primary.transform<T>(response, typeInfo)
        return if (result is NetworkResult.Error) {
            fallback.transform(response, typeInfo)
        } else {
            result
        }
    }
}
```

## Comparison: Before vs After

| Aspect | Before (Hack) | After (Clean) |
|--------|---------------|---------------|
| Add new format | Modify BaseRemoteDataSource | Just create new Transformer |
| DirectTransformer | Throws exception | Works standalone |
| OCP Compliance | ❌ Violates | ✅ Complies |
| LSP Compliance | ❌ Violates | ✅ Complies |
| Type Safety | Limited | Full with TypeInfo |
| Testability | Hard to mock | Easy to test |

## Migration Guide

If you had custom code checking for DirectTransformer:

**Before:**
```kotlin
if (transformer is DirectTransformer) {
    // Special handling
}
```

**After:**
```kotlin
// Just use it directly - no special handling needed
val result = transformer.transform<T>(response, typeInfo<T>())
```

## Conclusion

The refactored architecture with TypeInfo Passing achieves the goal of **"Infinite Flexibility with Maximum Simplicity"**:

- ✅ Support GraphQL, gRPC, XML, Protobuf, MessagePack, SOAP, etc.
- ✅ No core code modification required
- ✅ Clean architecture (OCP + LSP compliant)
- ✅ Type-safe dynamic deserialization
- ✅ Composable and testable

**The module is now truly "Universal".**
