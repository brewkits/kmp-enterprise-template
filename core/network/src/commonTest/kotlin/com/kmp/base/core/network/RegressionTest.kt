package com.kmp.base.core.network

import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class RegressionTest {
    private class Tokens : TokenProvider {
        var access: String? = "expired_access_token"

        override suspend fun getAccessToken() = access

        override suspend fun updateAccessToken(newToken: String) {
            access = newToken
        }

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private class Source(
        client: NetworkClient
    ) : BaseRemoteDataSource(client, ConfigurableErrorNormalizer()) {
        suspend fun shared(call: suspend () -> NetworkResult<Int>) = deduplicatedGet("key", call)
    }

    private val json = Json { ignoreUnknownKeys = true }

    private fun client(
        tokens: TokenProvider,
        engine: MockEngine
    ) = NetworkClient(Environment.DEMO, tokens, AuthConfig.commonRestPattern(), json, engine)

    @Test
    fun `an expired token is refreshed against the demo backend and the request replayed`() =
        runTest {
            val tokens = Tokens()
            val client = client(tokens, MockNetworkEngine.get(simulatedLatencyMs = 0L))

            val status = client.client.get("/v1/cs/customer_users/1").status

            assertEquals(HttpStatusCode.OK, status)
            assertEquals("valid_access_token", tokens.access)
        }

    @Test
    fun `a call that returns nothing succeeds on 204 and on null data`() =
        runTest {
            val replies = listOf("" to HttpStatusCode.NoContent, """{"data": null}""" to HttpStatusCode.OK)
            replies.forEach { (body, status) ->
                val source = Source(client(Tokens(), MockEngine { respond(body, status) }))

                assertIs<NetworkResult.Success<Unit>>(source.post<Unit>("/x"), "$status $body")
            }
        }

    @Test
    fun `cancelling one caller leaves a shared request running for the others`() =
        runTest {
            withContext(Dispatchers.Default) {
                val source = Source(client(Tokens(), MockEngine { respond("") }))
                val gate = CompletableDeferred<Unit>()
                val first = launch {
                    source.shared {
                        gate.await()
                        NetworkResult.Success(1)
                    }
                }
                delay(100)
                val second = async { source.shared { NetworkResult.Success(2) } }
                delay(100)

                first.cancel()
                gate.complete(Unit)

                assertEquals(NetworkResult.Success(1), second.await())
            }
        }
}
