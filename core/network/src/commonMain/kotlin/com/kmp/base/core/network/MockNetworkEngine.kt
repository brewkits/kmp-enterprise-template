package com.kmp.base.core.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import com.kmp.base.core.network.showcase.ChaosController
import com.kmp.base.core.network.showcase.ChaosState
import com.kmp.base.core.network.showcase.DemoRequestVerifier
import com.kmp.base.core.network.showcase.DemoServerConfig
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import kotlinx.coroutines.delay

/**
 * Advanced Mock Engine that simulates real-world server behavior:
 * - Network Latency (delay)
 * - Token Validation & Expiration (401 simulation)
 * - Refresh Token flow
 * - Comprehensive Feature Mocks (Chat, User, etc.) with Paging support
 */
object MockNetworkEngine {
    /** The one password the demo backend refuses; every other one signs in. */
    const val REJECTED_PASSWORD = "WrongPass"
    private const val MOCK_ACCESS_TOKEN = "valid_access_token"
    private const val MOCK_REFRESH_TOKEN = "valid_refresh_token"
    private const val EXPIRED_ACCESS_TOKEN = "expired_access_token"

    /** Answers `{"status": "ok"}`: a cheap authenticated call for the showcase probes. */
    const val PING_PATH = "/v1/showcase/ping"

    /** A small server-driven UI tree (see core:ui's SduiRenderer). */
    const val SDUI_HOME_PATH = "/v1/sdui/home"

    /**
     * [chaos]: faults to serve (DEMO's chaos panel); null serves none. [signingKey]: verify every
     * request's HMAC signature with it, as a real backend would, and answer 403 when it does not
     * hold; null accepts unsigned requests (tests).
     */
    fun get(
        simulatedLatencyMs: Long = 500L,
        chaos: ChaosController? = null,
        signingKey: String? = null,
        serverConfig: DemoServerConfig? = null,
    ): MockEngine {
        // One wallet per engine: its balances and history last as long as the app's client.
        val wallet = DemoWalletServer()
        val verifier = signingKey?.takeIf { it.isNotBlank() }?.let { DemoRequestVerifier(it) }
        return MockEngine { request ->
            val tampered = chaos?.takeTamper() == true
            // Without signing, an altered request cannot be told apart: it goes through.
            val refusal = verifier?.reject(request, tampered)
            if (refusal != null) {
                delay(simulatedLatencyMs)
                forbidden(refusal)
            } else {
                configRoute(request, serverConfig)
                    ?: transfersPaused(request, serverConfig)
                    ?: serve(request, wallet, simulatedLatencyMs, chaos)
            }
        }
    }

    private suspend fun MockRequestHandleScope.serve(
        request: HttpRequestData,
        wallet: DemoWalletServer,
        simulatedLatencyMs: Long,
        chaos: ChaosController?,
    ): HttpResponseData {
        val path = request.url.encodedPath
        val method = request.method.value
        val authHeader = request.headers["Authorization"]
        val params = request.url.parameters
        val faults = chaos?.state?.value

        // 1. Simulate Network Latency (0 in tests to avoid slow test suites)
        val latency = simulatedLatencyMs + (faults?.extraLatencyMs ?: 0L)
        if (latency > 0L) delay(latency)

        // A refresh renews a revoked session: requests replayed with the new token go through.
        if (path.contains("/v1/auth/token/refresh")) chaos?.renewSession()

        return injectedFault(chaos, faults, path.contains("/v1/auth/"), authHeader)
            ?: expiredToken(path, authHeader)
            ?: authRoute(request, path, method)
            ?: with(wallet) { route(request, path, method) }
            ?: sduiRoute(path, method)
            ?: accountRoute(path, method)
            ?: conversationRoute(request, path, method)
            ?: conversationMessagesRoute(request, path, method)
            ?: messagingRoute(path, method)
            ?: notFound(path)
    }

    // 2. Token expiration simulation.
    private fun MockRequestHandleScope.expiredToken(
        path: String,
        authHeader: String?,
    ): HttpResponseData? {
        if (authHeader != "Bearer $EXPIRED_ACCESS_TOKEN" || path.contains("auth/login")) return null
        return respond(
            content = ByteReadChannel("""{"error": {"code": "401", "message": "Token expired"}}"""),
            status = HttpStatusCode.Unauthorized,
            headers = headersOf("Content-Type", ContentType.Application.Json.toString())
        )
    }

    // Health check and session endpoints.
    private fun MockRequestHandleScope.authRoute(
        request: HttpRequestData,
        path: String,
        method: String,
    ): HttpResponseData? =
        when {
            path.endsWith(PING_PATH) && method == "GET" -> {
                respond(
                    content = ByteReadChannel("""{"data": {"status": "ok"}}"""),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            // --- AUTH: LOGIN, REJECTED --- so failure handling can be exercised offline.
            path.endsWith("/v1/auth/login") && method == "POST" &&
                (request.body as? TextContent)?.text?.contains(REJECTED_PASSWORD) == true -> {
                respond(
                    content = ByteReadChannel("""{"error": {"code": "400", "message": "Invalid credentials"}}"""),
                    status = HttpStatusCode.BadRequest,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            // --- AUTH: LOGIN ---
            path.endsWith("/v1/auth/login") && method == "POST" -> {
                respond(
                    content = ByteReadChannel(
                        """
                        {
                            "data": {
                                "id": "1",
                                "accessToken": "$MOCK_ACCESS_TOKEN",
                                "refreshToken": "$MOCK_REFRESH_TOKEN",
                                "expiresIn": 3600
                            }
                        }
                        """.trimIndent()
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            // --- AUTH: REFRESH TOKEN ---
            path.contains("/v1/auth/token/refresh") && method == "POST" -> {
                respond(
                    content = ByteReadChannel(
                        """
                        {
                            "data": {
                                "accessToken": "$MOCK_ACCESS_TOKEN",
                                "refreshToken": "$MOCK_REFRESH_TOKEN"
                            }
                        }
                        """.trimIndent()
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            else -> {
                null
            }
        }

    // Device registration, attestation and the user profile.
    private fun MockRequestHandleScope.accountRoute(
        path: String,
        method: String,
    ): HttpResponseData? =
        when {
            // --- DEVICE: PUSH TOKEN AND ATTESTATION ---
            path.endsWith("/v1/devices") && method == "POST" -> {
                respond(
                    content = ByteReadChannel("""{"data": {"accepted": true}}"""),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            path.endsWith("/v1/device/attestation/challenge") && method == "GET" -> {
                respond(
                    content = ByteReadChannel("""{"data": {"nonce": "demo-challenge"}}"""),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            path.endsWith("/v1/device/attestation") && method == "POST" -> {
                respond(
                    content = ByteReadChannel("""{"data": {"accepted": true}}"""),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            // --- USER: PROFILE ---
            path.contains("/v1/cs/customer_users/") && method == "GET" -> {
                respond(
                    content = ByteReadChannel(
                        """
                        {
                            "data": {
                                "id": "1",
                                "email": "demo@brewkits.dev",
                                "name": "Demo User",
                                "avatar": "https://api.dicebear.com/7.x/avataaars/svg?seed=Demo",
                                "phone": "0987654321"
                            }
                        }
                        """.trimIndent()
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            else -> {
                null
            }
        }

    // The conversation list, paged.
    private fun MockRequestHandleScope.conversationRoute(
        request: HttpRequestData,
        path: String,
        method: String,
    ): HttpResponseData? {
        val params = request.url.parameters
        return when {
            // --- CHAT: CONVERSATIONS LIST (with Paging) ---
            (path.contains("/v1/cs/conversations") || path.contains("/v1/conversations")) &&
                method == "GET" && !path.contains("/messages") -> {
                val page = params["page"]?.toIntOrNull() ?: 1
                val perPage = params["per_page"]?.toIntOrNull() ?: 20
                val totalItems = 100
                val totalPages = (totalItems + perPage - 1) / perPage

                val items = (0 until perPage)
                    .map { i ->
                        val id = (page - 1) * perPage + i + 1
                        if (id > totalItems) return@map null
                        """
                        {
                            "id": $id,
                            "title": "Customer Support #$id",
                            "lastMessage": "This is the last message of conversation $id",
                            "updatedAt": "2024-04-15T${10 + (id % 12)}:00:00Z",
                            "unreadCount": ${if (id % 5 == 0) 2 else 0}
                        }
                        """.trimIndent()
                    }.filterNotNull()
                    .joinToString(",")

                respond(
                    content = ByteReadChannel(
                        """
                        {
                            "data": {
                                "items": [$items],
                                "total": $totalItems,
                                "page": $page,
                                "perPage": $perPage,
                                "totalPages": $totalPages
                            }
                        }
                        """.trimIndent()
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            else -> {
                null
            }
        }
    }

    // Messages of one conversation, paged.
    private fun MockRequestHandleScope.conversationMessagesRoute(
        request: HttpRequestData,
        path: String,
        method: String,
    ): HttpResponseData? {
        val params = request.url.parameters
        return when {
            // --- CHAT: MESSAGES IN CONVERSATION (with Paging) ---
            path.contains("/v1/cs/conversations/") && path.contains("/messages") && method == "GET" -> {
                val page = params["page"]?.toIntOrNull() ?: 1
                val perPage = params["per_page"]?.toIntOrNull() ?: 20
                val totalItems = 200
                val totalPages = (totalItems + perPage - 1) / perPage
                val convId = path.split("/").find { it.toIntOrNull() != null } ?: "1"

                val items = (0 until perPage)
                    .map { i ->
                        val id = (page - 1) * perPage + i + 1
                        if (id > totalItems) return@map null
                        val isMe = id % 2 == 0
                        """
                        {
                            "id": $id,
                            "conversationId": $convId,
                            "senderId": "${if (isMe) "1" else "agent_1"}",
                            "text": "Message #$id in conversation $convId",
                            "createdAt": "2024-04-15T09:${id % 60}:00Z"
                        }
                        """.trimIndent()
                    }.filterNotNull()
                    .joinToString(",")

                respond(
                    content = ByteReadChannel(
                        """
                        {
                            "data": {
                                "items": [$items],
                                "total": $totalItems,
                                "page": $page,
                                "perPage": $perPage,
                                "totalPages": $totalPages
                            }
                        }
                        """.trimIndent()
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            else -> {
                null
            }
        }
    }

    // Sending, badges, read receipts and media upload.
    private fun MockRequestHandleScope.messagingRoute(
        path: String,
        method: String,
    ): HttpResponseData? =
        when {
            // --- CHAT: SEND MESSAGE ---
            (path.contains("/v1/cs/conversation_messages") || path.contains("/v1/messages/send")) &&
                method == "POST" -> {
                respond(
                    content = ByteReadChannel(
                        """
                        {
                            "data": {
                                "id": ${kotlin.random.Random.nextInt(10000, 99999)},
                                "conversationId": 1,
                                "senderId": "1",
                                "text": "Mock message from demo server",
                                "createdAt": "2024-04-15T11:00:00Z"
                            }
                        }
                        """.trimIndent()
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            // --- CHAT: MESSAGE BADGE ---
            path.contains("/v1/cs/conversation_messages/badge") && method == "GET" -> {
                respond(
                    content = ByteReadChannel(
                        """
                        {
                            "data": {
                                "unread_total": 2,
                                "archived_unread_total": 0
                            }
                        }
                        """.trimIndent()
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            // --- CHAT: MARK READ ---
            path.contains("/mark_read_messages") && method == "POST" -> {
                respond(
                    content = ByteReadChannel("""{"data": {"success": true}}"""),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            // --- CHAT: MEDIA UPLOAD ---
            path.contains("/v1/cs/media/upload") && method == "POST" -> {
                respond(
                    content = ByteReadChannel(
                        """
                        {
                            "data": {
                                "url": "https://picsum.photos/800/600",
                                "id": 999
                            }
                        }
                        """.trimIndent()
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            else -> {
                null
            }
        }

    private fun MockRequestHandleScope.notFound(path: String): HttpResponseData =
        respond(
            content = ByteReadChannel(
                """
                {
                    "error": {
                        "code": "MOCK_404",
                        "message": "Mock API Not Found: $path"
                    }
                }
                """.trimIndent()
            ),
            status = HttpStatusCode.NotFound,
            headers = headersOf("Content-Type", ContentType.Application.Json.toString())
        )

    // Injected faults. The answers are ordinary HTTP responses; everything that follows
    // (retry, circuit breaker, token refresh) is the production client's own handling.
    private fun MockRequestHandleScope.injectedFault(
        chaos: ChaosController?,
        faults: ChaosState?,
        isAuthEndpoint: Boolean,
        authHeader: String?,
    ): HttpResponseData? =
        when {
            faults?.serverErrors == true && !isAuthEndpoint -> {
                respond(
                    content = ByteReadChannel("""{"error": {"code": "503", "message": "Service unavailable"}}"""),
                    status = HttpStatusCode.ServiceUnavailable,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            authHeader != null && !isAuthEndpoint && tokenRejected(chaos, faults) -> {
                respond(
                    content = ByteReadChannel("""{"error": {"code": "401", "message": "Token expired"}}"""),
                    status = HttpStatusCode.Unauthorized,
                    headers = headersOf("Content-Type", ContentType.Application.Json.toString())
                )
            }

            else -> {
                null
            }
        }
}

/** A revoked session, or the one-shot expiry, turns an authenticated call away with a 401. */
private fun tokenRejected(
    chaos: ChaosController?,
    faults: ChaosState?,
): Boolean = faults?.sessionExpired == true || chaos?.takeTokenExpiry() == true

// Server-driven UI: the layout and its copy come from the server, the app only renders.
private fun MockRequestHandleScope.sduiRoute(
    path: String,
    method: String,
): HttpResponseData? {
    if (!path.endsWith(MockNetworkEngine.SDUI_HOME_PATH) || method != "GET") return null
    val tree =
        """
        {"type": "column", "children": [
          {"type": "text", "props": {"text": "No fee on transfers this week"}},
          {"type": "text", "props": {"text": "Split a dinner bill, then send your share."}},
          {"type": "button", "props": {"label": "Open Split the bill", "actionUrl": "kmpbase://miniapp/splitbill"}}
        ]}
        """.trimIndent()
    return respond(
        content = ByteReadChannel("""{"data": $tree}"""),
        status = HttpStatusCode.OK,
        headers = headersOf("Content-Type", ContentType.Application.Json.toString())
    )
}

/** 403, not 401: a bad signature is not an expired session, and must not trigger a refresh. */
private fun MockRequestHandleScope.forbidden(reason: String): HttpResponseData =
    respond(
        content = ByteReadChannel("""{"error": {"code": "$reason", "message": "Request signature rejected"}}"""),
        status = HttpStatusCode.Forbidden,
        headers = headersOf("Content-Type", ContentType.Application.Json.toString()),
    )

/** GET /v1/config: the demo backend's remote config, as `{"data": {"key": "value", ...}}`. */
private fun MockRequestHandleScope.configRoute(
    request: HttpRequestData,
    config: DemoServerConfig?,
): HttpResponseData? {
    val isConfig = request.method.value == "GET" && request.url.encodedPath.endsWith(DemoServerConfig.CONFIG_PATH)
    if (config == null || !isConfig) return null
    val values = JsonObject(config.values.value.mapValues { (_, v) -> JsonPrimitive(v) })
    return respond(
        content = ByteReadChannel("""{"data": $values}"""),
        status = HttpStatusCode.OK,
        headers = headersOf("Content-Type", ContentType.Application.Json.toString()),
    )
}

/**
 * The backend's kill switch: with `transfers_enabled` set to false, a transfer is refused with
 * 423 Locked, whatever the app believes. The app's own copy of the flag only hides the button.
 */
private fun MockRequestHandleScope.transfersPaused(
    request: HttpRequestData,
    config: DemoServerConfig?,
): HttpResponseData? {
    val paused = config?.values?.value?.get(TRANSFERS_ENABLED_KEY) == "false"
    val isTransfer = request.method.value == "POST" && request.url.encodedPath.endsWith("/v1/wallet/transfers")
    if (!paused || !isTransfer) return null
    return respond(
        content = ByteReadChannel("""{"error": {"code": "transfers_paused", "message": "Transfers are paused"}}"""),
        status = HttpStatusCode.Locked,
        headers = headersOf("Content-Type", ContentType.Application.Json.toString()),
    )
}

private const val TRANSFERS_ENABLED_KEY = "transfers_enabled"
