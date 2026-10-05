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
        private val SIGNED_HEADERS = listOf("X-Timestamp", "X-Signature", "X-Device-ID", "X-Nonce")

        /**
         * The bytes that will be sent. A streamed body cannot be read here without consuming
         * it; it is signed as empty (as before) and the server must not rely on its hash.
         */
        private fun bodyBytesOf(body: Any): ByteArray =
            when (body) {
                is OutgoingContent.ByteArrayContent -> {
                    body.bytes()
                }

                is OutgoingContent.NoContent -> {
                    ByteArray(0)
                }

                else -> {
                    AppLogger.w("HmacPlugin", "Body of type ${body::class.simpleName} is not covered by the signature")
                    ByteArray(0)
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
            // Signing used to happen in HttpRequestPipeline.State, before ContentNegotiation
            // had serialised the body: the body was still an object, not TextContent, so the
            // body hash was always empty and a man-in-the-middle could rewrite any POST body
            // without breaking the signature. HttpSend runs with the final OutgoingContent, and
            // again for every retry, so each attempt also gets a fresh timestamp and nonce.
            scope.plugin(HttpSend).intercept { request ->
                SIGNED_HEADERS.forEach { request.headers.remove(it) }
                try {
                    val queryParams = request.url.parameters
                        .entries()
                        .associate { (k, v) -> k to (v.firstOrNull() ?: "") }
                    val headers = plugin.signer.sign(
                        path = request.url.build().encodedPath,
                        queryParams = queryParams,
                        bodyBytes = bodyBytesOf(request.body),
                    )
                    headers.forEach { (name, value) -> request.headers.append(name, value) }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AppLogger.e("HmacPlugin", "Failed to sign request: ${e.message}")
                    // Do not block the request — proceed unsigned so the server can
                    // reject it gracefully (403) rather than the client hanging.
                }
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
