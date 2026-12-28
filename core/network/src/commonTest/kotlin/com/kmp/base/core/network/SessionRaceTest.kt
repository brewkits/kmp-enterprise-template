package com.kmp.base.core.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A token refresh that finishes after its session ended must not touch what came after. */
class SessionRaceTest {
    private class Tokens : TokenProvider {
        var access: String? = "old"
        var refresh: String? = "r1"
        var loggedOut = 0

        override suspend fun getAccessToken() = access

        override suspend fun getRefreshToken() = refresh

        override suspend fun updateAccessToken(newToken: String) {
            access = newToken
        }

        override suspend fun updateRefreshToken(newToken: String) {
            refresh = newToken
        }

        override suspend fun clearTokens() {
            access = null
            refresh = null
        }

        override suspend fun notifyUnauthenticated() {
            loggedOut++
        }
    }

    private val tokens = Tokens()

    private fun client(engine: MockEngine): NetworkClient {
        val json = Json { ignoreUnknownKeys = true }
        return NetworkClient(Environment.DEMO, tokens, AuthConfig.EMPTY, json, engine)
    }

    /** Runs a call whose refresh is answered with [status] only after [meanwhile] has run. */
    private fun duringRefresh(
        status: HttpStatusCode = HttpStatusCode.OK,
        meanwhile: suspend (NetworkClient) -> Unit,
    ) = runTest {
        val started = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Unit>()
        val engine = MockEngine { request ->
            when {
                request.url.encodedPath.endsWith("/refresh") -> {
                    started.complete(Unit)
                    answer.await()
                    val body = """{"data":{"accessToken":"new","refreshToken":"r2"}}"""
                    respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
                }

                request.headers[HttpHeaders.Authorization] == "Bearer new" -> {
                    respond("ok")
                }

                else -> {
                    respond("", HttpStatusCode.Unauthorized, headersOf(HttpHeaders.WWWAuthenticate, "Bearer"))
                }
            }
        }
        val client = client(engine)
        val call = launch { runCatching { client.client.get("/v1/wallet") } }
        started.await()
        meanwhile(client)
        answer.complete(Unit)
        call.join()
    }

    private suspend fun signOut(client: NetworkClient) {
        tokens.clearTokens()
        client.clearCachedAuthTokens()
    }

    @Test
    fun aRefreshStoresItsTokensWhileTheSessionLasts() {
        duringRefresh { }
        assertEquals("new", tokens.access)
        assertEquals("r2", tokens.refresh)
    }

    @Test
    fun signingOutDuringARefreshStaysSignedOut() {
        duringRefresh { signOut(it) }
        assertNull(tokens.access)
        assertNull(tokens.refresh)
    }

    @Test
    fun aLateRefreshDoesNotReplaceTheNextUsersTokens() {
        duringRefresh {
            signOut(it)
            tokens.updateAccessToken("userB")
            tokens.updateRefreshToken("rB")
        }
        assertEquals("userB", tokens.access)
        assertEquals("rB", tokens.refresh)
    }

    @Test
    fun aLateRejectionDoesNotSignTheNextUserOut() {
        duringRefresh(HttpStatusCode.Unauthorized) {
            signOut(it)
            tokens.updateAccessToken("userB")
            tokens.updateRefreshToken("rB")
        }
        assertEquals("userB", tokens.access)
        assertEquals(0, tokens.loggedOut)
    }

    @Test
    fun aRejectedRefreshEndsItsOwnSessionOnce() {
        duringRefresh(HttpStatusCode.Unauthorized) { }
        assertNull(tokens.access)
        assertEquals(1, tokens.loggedOut)
    }

    @Test
    fun revokingSendsTheRefreshTokenWithoutABearerToken() =
        runTest {
            var body = ""
            var authorization: String? = "unset"
            var path = ""
            val revoked = client(
                MockEngine { request ->
                    path = request.url.encodedPath
                    authorization = request.headers[HttpHeaders.Authorization]
                    body = (request.body as TextContent).text
                    respond("", HttpStatusCode.NoContent)
                },
            ).revokeSession("r1")

            assertTrue(revoked)
            assertEquals("/v1/auth/logout", path)
            assertNull(authorization)
            assertEquals("""{"refresh_token":"r1"}""", body)
        }

    @Test
    fun aFailedRevokeIsReportedNotThrown() =
        runTest {
            assertFalse(client(MockEngine { error("no network") }).revokeSession("r1"))
        }
}
