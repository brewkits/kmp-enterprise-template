package com.kmp.base.core.network.security

import com.kmp.base.core.logger.AppLogger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpClientPlugin
import io.ktor.client.plugins.api.*
import io.ktor.client.request.HttpRequestPipeline
import io.ktor.client.statement.HttpResponsePipeline
import io.ktor.http.HttpHeaders
import io.ktor.util.AttributeKey
import io.ktor.http.content.TextContent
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
            // ── Request: sign before sending ──────────────────────────────────
            scope.requestPipeline.intercept(HttpRequestPipeline.State) {
                try {
                    val path = context.url.buildString()
                    val queryParams = context.url.parameters
                        .entries()
                        .associate { (k, v) -> k to (v.firstOrNull() ?: "") }

                    // Extract body text for signature (empty for GET)
                    val bodyText = when (val body = context.body) {
                        is TextContent -> body.text
                        else -> ""
                    }

                    val headers = plugin.signer.sign(
                        path = context.url.build().encodedPath,
                        queryParams = queryParams,
                        body = bodyText,
                    )

                    headers.forEach { (name, value) ->
                        context.headers.append(name, value)
                    }
                } catch (e: Exception) {
                    AppLogger.e("HmacPlugin", "Failed to sign request: ${e.message}")
                    // Do not block the request — proceed unsigned so the server can
                    // reject it gracefully (403) rather than the client hanging.
                }
                proceed()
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
