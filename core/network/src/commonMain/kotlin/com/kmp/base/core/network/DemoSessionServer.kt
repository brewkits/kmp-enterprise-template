package com.kmp.base.core.network

import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * The demo backend's sessions: sign-in, refresh, sign-out and account deletion. A session that
 * was ended here stays ended: its access token gets 401 and its refresh token renews nothing.
 *
 * Tokens it has never seen are accepted: this server forgets everything when the app restarts,
 * while the app keeps its session.
 */
internal class DemoSessionServer {
    private data class Sessions(
        val issued: Set<String> = emptySet(),
        val revoked: Set<String> = emptySet(),
    )

    private val state = MutableStateFlow(Sessions())

    /** 401 for a call made with a revoked session, null when the call may go on. */
    private fun MockRequestHandleScope.turnAway(
        path: String,
        authHeader: String?,
    ): HttpResponseData? {
        val session = authHeader?.removePrefix("Bearer ")?.sessionOf(ACCESS)
        val revoked = session in state.value.revoked && "/v1/auth/" !in path
        return if (revoked) unauthorized() else null
    }

    fun MockRequestHandleScope.route(
        request: HttpRequestData,
        path: String,
        method: String,
    ): HttpResponseData? = turnAway(path, request.headers["Authorization"]) ?: endpoint(request, "$method $path")

    private fun MockRequestHandleScope.endpoint(
        request: HttpRequestData,
        call: String,
    ): HttpResponseData? =
        when (call) {
            "POST /v1/auth/login" -> {
                signIn(request.bodyText())
            }

            "POST /v1/auth/token/refresh" -> {
                val session = refreshToken(request)?.sessionOf(REFRESH)
                if (session in state.value.revoked) unauthorized() else tokens(session ?: open())
            }

            "POST /v1/auth/logout" -> {
                refreshToken(request)?.sessionOf(REFRESH)?.let { revoke(setOf(it)) }
                noContent()
            }

            "DELETE /v1/account" -> {
                val session = request.headers["Authorization"]?.removePrefix("Bearer ")?.sessionOf(ACCESS)
                revoke(state.value.issued + setOfNotNull(session))
                noContent()
            }

            else -> {
                null
            }
        }

    private fun MockRequestHandleScope.signIn(body: String): HttpResponseData {
        if (MockNetworkEngine.REJECTED_PASSWORD in body) return json(WRONG_PASSWORD, HttpStatusCode.BadRequest)
        return tokens(open(), extra = """"id": "1", "expiresIn": 3600, """)
    }

    /** A new session, never one that was handed out or revoked before. */
    private fun open(): String {
        var session = ""
        state.update { sessions ->
            session = generateSequence(0) { it + 1 }
                .map { if (it == 0) "" else "_$it" }
                .first { it !in sessions.issued && it !in sessions.revoked }
            sessions.copy(issued = sessions.issued + session)
        }
        return session
    }

    private fun revoke(sessions: Set<String>) = state.update { it.copy(revoked = it.revoked + sessions) }

    private fun refreshToken(request: HttpRequestData): String? =
        runCatching { Json.decodeFromString<JsonObject>(request.bodyText())["refresh_token"] }
            .getOrNull()
            ?.jsonPrimitive
            ?.contentOrNull

    /** Which session a token of [kind] belongs to; null for a token this server did not make. */
    private fun String.sessionOf(kind: String): String? = if (startsWith(kind)) removePrefix(kind) else null

    private fun MockRequestHandleScope.tokens(
        session: String,
        extra: String = "",
    ) = json(
        """{"data": {$extra"accessToken": "$ACCESS$session", "refreshToken": "$REFRESH$session"}}""",
        HttpStatusCode.OK,
    )

    private companion object {
        const val ACCESS = "valid_access_token"
        const val REFRESH = "valid_refresh_token"
    }
}

private const val SESSION_ENDED = """{"error": {"code": "401", "message": "Session ended"}}"""

private const val WRONG_PASSWORD = """{"error": {"code": "400", "message": "Invalid credentials"}}"""

private fun MockRequestHandleScope.unauthorized() = json(SESSION_ENDED, HttpStatusCode.Unauthorized)

private fun MockRequestHandleScope.noContent() = json("", HttpStatusCode.NoContent)

private fun MockRequestHandleScope.json(
    body: String,
    status: HttpStatusCode,
) = respond(
    content = ByteReadChannel(body),
    status = status,
    headers = headersOf("Content-Type", ContentType.Application.Json.toString()),
)
