package com.kmp.base.core.network.security

import com.kmp.base.core.logger.AppLogger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpClientPlugin
import io.ktor.client.plugins.api.*
import io.ktor.client.statement.HttpResponsePipeline
import io.ktor.http.HttpHeaders
import io.ktor.util.AttributeKey
import io.ktor.http.content.OutgoingContent
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.plugin
import io.ktor.http.fromHttpToGmtDate
import kotlin.time.Clock

/**
 * Ktor HttpClient Plugin that signs every outgoing request using HMAC-SHA256.
 *
 * This plugin wraps [HmacRequestSigner] and integrates it into the Ktor pipeline:
 * - **Request phase**: computes and attaches `X-Timestamp`, `X-Signature`, `X-Device-ID`, `X-Nonce` headers.
 * - **Response phase**: reads the `Date` header and syncs the clock offset for future requests.
 *
 * ## Installation
 * ```kotlin
 * val client = HttpClient(engine) {
 *     install(HmacPlugin) {
 *         apiKey = environment.xApiKey
 *         deviceIdProvider = { deviceIdentityService.getHashedId() }
 *     }
 * }
 * ```
 *
 * ## Security note
 * The `apiKey` should come from [Environment.xApiKey], which is injected via Koin
 * and sourced from `local.properties` (gitignored) or CI environment variables.
 * Never hardcode the key in source code.
 */
class HmacPlugin private constructor(
    private val signer: HmacRequestSigner,
) {
    class Config {
        /** API key used as part of the HMAC signing secret. */
        var apiKey: String = ""

        /** Provider for the hashed device identifier. */
        var deviceIdProvider: suspend () -> String = { "" }

        /** Clock instance (injectable for testing). */
        var clock: Clock = Clock.System
    }

    companion object Plugin : HttpClientPlugin<Config, HmacPlugin> {
        private val SIGNED_HEADERS = listOf(
            HmacRequestSigner.SIGNATURE_VERSION_HEADER,
            "X-Timestamp",
            "X-Signature",
            "X-Device-ID",
            "X-Nonce",
        )

        /**
         * The bytes that will be sent, or `null` for a body that cannot be read here without
         * consuming it (multipart, channels). Such a request is signed with UNSIGNED-PAYLOAD,
         * so the server knows the body is not covered instead of checking a wrong hash.
         */
        private fun bodyBytesOf(body: Any): ByteArray? =
            when (body) {
                is OutgoingContent.ByteArrayContent -> {
                    body.bytes()
                }

                is OutgoingContent.NoContent -> {
                    ByteArray(0)
                }

                else -> {
                    AppLogger.w("HmacPlugin", "Body of type ${body::class.simpleName} is not covered by the signature")
                    null
                }
            }

        override val key = AttributeKey<HmacPlugin>("HmacPlugin")

        override fun prepare(block: Config.() -> Unit): HmacPlugin {
            val config = Config().apply(block)
            require(config.apiKey.isNotBlank()) { "HmacPlugin: apiKey must not be blank" }
            val signer = HmacRequestSigner(
                apiKey = config.apiKey,
                deviceIdProvider = config.deviceIdProvider,
                clock = config.clock,
            )
            return HmacPlugin(signer)
        }

        override fun install(
            plugin: HmacPlugin,
            scope: HttpClient
        ) {
            // ── Request: sign right before each send ──────────────────────────
            //
            // Not in HttpRequestPipeline.State, which runs before ContentNegotiation has serialised
            // the body: the body is still an object there, not TextContent, so the body hash would
            // always be empty and a man-in-the-middle could rewrite any POST body without breaking
            // the signature. HttpSend runs with the final OutgoingContent, and again for every
            // retry, so each attempt also gets a fresh timestamp and nonce.
            scope.plugin(HttpSend).intercept { request ->
                SIGNED_HEADERS.forEach { request.headers.remove(it) }
                // A signing failure propagates: sending the request unsigned would only defer
                // the error to the server and hide its cause.
                // Every value of a repeated parameter: signing only the first let ?id=1&id=2
                // carry a valid signature for ?id=1.
                val query = request.url.parameters
                    .entries()
                    .flatMap { (k, values) -> values.map { k to it } }
                val headers = plugin.signer.sign(
                    method = request.method.value,
                    encodedPath = request.url.build().encodedPath,
                    query = query,
                    bodyBytes = bodyBytesOf(request.body),
                )
                headers.forEach { (name, value) -> request.headers.append(name, value) }
                execute(request)
            }

            // ── Response: sync clock offset ───────────────────────────────────
            scope.responsePipeline.intercept(HttpResponsePipeline.Receive) {
                try {
                    val dateHeader = context.response.headers[HttpHeaders.Date]
                    if (dateHeader != null) {
                        val serverDate = dateHeader.fromHttpToGmtDate()
                        plugin.signer.syncClockOffset(serverDate.timestamp)
                    }
                } catch (_: Exception) {
                    // Clock sync is best-effort — never crash on parse failures
                }
                proceed()
            }
        }
    }
}
