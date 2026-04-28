package com.kmp.base.core.network.transformer

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.util.reflect.TypeInfo
import com.kmp.base.core.network.NetworkResult

/**
 * XML transformer for XML-based APIs.
 *
 * Expects XML response like:
 * ```xml
 * <?xml version="1.0"?>
 * <response>
 *   <data>
 *     <user>
 *       <id>1</id>
 *       <name>John</name>
 *     </user>
 *   </data>
 *   <error>
 *     <code>ERROR_CODE</code>
 *     <message>Error message</message>
 *   </error>
 * </response>
 * ```
 *
 * Note: This is a basic implementation. For production use, consider:
 * - Adding kotlinx-serialization-xml or similar library
 * - Custom XML parsing logic based on your API structure
 * - SAX/DOM parsing for complex structures
 *
 * Currently returns raw XML string. Override this class to add proper XML deserialization.
 */
open class XmlTransformer : ResponseTransformer {
    override suspend fun <T> transform(
        response: HttpResponse,
        typeInfo: TypeInfo
    ): NetworkResult<T> {
        return try {
            val xmlContent = response.bodyAsText()

            // Basic implementation: return raw XML as string
            // Override this method to add proper XML deserialization
            // Note: In a real implementation, you could use typeInfo to guide XML parsing
            @Suppress("UNCHECKED_CAST")
            NetworkResult.Success(xmlContent as T)
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e,
                apiError = null
            )
        }
    }

    override fun canHandle(response: HttpResponse): Boolean {
        val contentType = response.contentType()
        return contentType?.match(ContentType.Application.Xml) == true ||
            contentType?.match(ContentType.Text.Xml) == true
    }

    /**
     * Override this method to implement custom XML parsing logic.
     *
     * Example:
     * ```kotlin
     * class MyXmlTransformer : XmlTransformer() {
     *     override fun parseXml(xmlContent: String, typeInfo: TypeInfo): MyDataClass {
     *         // Use your XML parsing library here
     *         // typeInfo can guide the parsing process
     *         return XmlParser.parse(xmlContent)
     *     }
     * }
     * ```
     */
    protected open fun <T> parseXml(
        xmlContent: String,
        typeInfo: TypeInfo
    ): T {
        throw NotImplementedError(
            "XML parsing not implemented. " +
                "Please override parseXml() method or use a library like kotlinx-serialization-xml"
        )
    }
}
