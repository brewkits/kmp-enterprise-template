package com.kmp.base.integration

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.networknt.schema.InputFormat
import com.networknt.schema.JsonSchemaFactory
import com.networknt.schema.SchemaLocation
import com.networknt.schema.SpecVersion.VersionFlag
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray
import java.io.File

/** What a call did that doc/backend/openapi.yaml does not allow. */
class ContractViolation(
    message: String,
) : AssertionError(message)

/**
 * doc/backend/openapi.yaml, enforced on real traffic. [checking] puts it between a client and a
 * server; every breach is collected in [violations], because the client turns exceptions into
 * ordinary failed results.
 */
class OpenApiContract(
    private val file: File = File("../doc/backend/openapi.yaml"),
) {
    private val document: JsonNode = ObjectMapper(YAMLFactory()).readTree(file)
    private val schemas = JsonSchemaFactory.getInstance(VersionFlag.V202012)

    /** `POST /v1/wallet/transfers`, for everything the contract documents. */
    val operations: Set<String> = document["paths"]
        .fields()
        .asSequence()
        .flatMap { (path, item) -> item.fieldNames().asSequence().map { "${it.uppercase()} $path" } }
        .toSet()

    /** `POST /v1/wallet/transfers 201`, for every answer seen. */
    val exercised = mutableSetOf<String>()
    val violations = mutableListOf<String>()

    fun checking(server: MockEngine): MockEngine =
        MockEngine { request ->
            val answer = server.config.requestHandlers
                .single()
                .invoke(this, request)
            val body = (answer.body as? ByteReadChannel)?.readRemaining()?.readByteArray() ?: ByteArray(0)
            check(request, answer, body.decodeToString())
            respond(body, answer.statusCode, answer.headers)
        }

    fun assertKept() {
        if (violations.isNotEmpty()) throw ContractViolation(violations.joinToString("\n"))
    }

    private fun check(
        request: HttpRequestData,
        answer: HttpResponseData,
        answerBody: String,
    ) {
        val path = document["paths"].fieldNames().asSequence().firstOrNull { it.matches(request.url.encodedPath) }
        val call = "${request.method.value} ${path ?: request.url.encodedPath}"
        val operation = path?.let { document["paths"][it][request.method.value.lowercase()] }
        if (operation == null) {
            violations += "$call is not in the contract"
            return
        }
        val status = answer.statusCode.value.toString()
        exercised += "$call $status"
        checkParameters(call, operation, request)
        checkBody("$call request", operation["requestBody"], request.text())
        val response = operation["responses"][status]
        if (response == null) {
            violations += "$call answered $status, which the contract does not list"
        } else {
            checkBody("$call $status", response.resolved(), answerBody)
        }
    }

    private fun checkParameters(
        call: String,
        operation: JsonNode,
        request: HttpRequestData,
    ) {
        val declared = operation["parameters"].orEmpty().associateBy { it["name"].asText() }
        (request.url.parameters.names() - declared.keys).forEach { violations += "$call: undocumented query '$it'" }
        declared.values.filter { it["in"].asText() == "header" && it["required"]?.asBoolean() == true }.forEach {
            val name = it["name"].asText()
            if (request.headers[name].isNullOrEmpty()) violations += "$call: header $name is missing"
        }
        val isPublic = operation["security"]?.isEmpty == true
        val hasToken = request.headers["Authorization"]?.startsWith("Bearer ") == true
        if (!isPublic && !hasToken) violations += "$call: sent without a bearer token"
    }

    private fun checkBody(
        what: String,
        declared: JsonNode?,
        body: String,
    ) {
        val reference = declared?.at("/content/application~1json/schema/\$ref")?.asText().orEmpty()
        if (reference.isEmpty()) {
            if (body.isNotEmpty()) violations += "$what: a body where the contract has none"
            return
        }
        val schema = schemas.getSchema(SchemaLocation.of(file.canonicalFile.toURI().toString() + reference))
        violations += runCatching { schema.validate(body, InputFormat.JSON).map { "$what: ${it.message}" } }
            .getOrElse { listOf("$what: not JSON ($it)") }
    }

    private fun JsonNode.resolved(): JsonNode {
        val reference = this["\$ref"] ?: return this
        return document.at(reference.asText().removePrefix("#"))
    }

    private fun JsonNode?.orEmpty(): List<JsonNode> = this?.toList().orEmpty()

    /** `/v1/users/{id}` matches `/v1/users/2`. */
    private fun String.matches(path: String): Boolean {
        val fixedParts = split(Regex("\\{[^}]+}")).map { Regex.escape(it) }
        return Regex(fixedParts.joinToString("[^/]+")).matches(path)
    }

    private fun HttpRequestData.text(): String =
        when (val content = body) {
            is TextContent -> content.text
            is OutgoingContent.ByteArrayContent -> content.bytes().decodeToString()
            else -> ""
        }
}
