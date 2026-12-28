package com.kmp.base.integration

import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.network.transformer.StandardRestTransformer
import com.kmp.base.data.DeviceRemoteDataSource
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The device endpoints against the demo backend: paths, envelope and serialization. */
class DeviceEndpointsTest {
    private val json = Json { ignoreUnknownKeys = true }

    private var loggedOut = false

    private val device = deviceAgainst(MockNetworkEngine.get(simulatedLatencyMs = 0L))

    private fun deviceAgainst(engine: MockEngine) =
        DeviceRemoteDataSource(
            networkClient = NetworkClient(
                environment = Environment.DEMO,
                tokenProvider = object : TokenProvider {
                    override suspend fun getAccessToken(): String? = null

                    override suspend fun getRefreshToken(): String? = null

                    override suspend fun updateAccessToken(newToken: String) = Unit

                    override suspend fun updateRefreshToken(newToken: String) = Unit

                    override suspend fun clearTokens() = Unit

                    override suspend fun notifyUnauthenticated() {
                        loggedOut = true
                    }
                },
                authConfig = AuthConfig.EMPTY,
                json = json,
                engine = engine
            ),
            errorNormalizer = ConfigurableErrorNormalizer(),
            responseTransformer = StandardRestTransformer(),
            platform = "android"
        )

    @Test
    fun `push token registration is accepted`() =
        runTest {
            assertTrue(device.registerPushToken("token"))
        }

    @Test
    fun `attestation challenge and verification round trip`() =
        runTest {
            assertEquals("demo-challenge", device.challenge())
            assertTrue(device.verify(nonce = "demo-challenge", token = "token", keyId = null))
        }

    // A real backend that has not implemented these endpoints yet must cost nothing but the feature.
    @Test
    fun `a backend without the endpoints is tolerated quietly`() =
        runTest {
            listOf(HttpStatusCode.NotFound, HttpStatusCode.Unauthorized, HttpStatusCode.InternalServerError)
                .forEach { status ->
                    val missing = deviceAgainst(MockEngine { respond("", status) })

                    assertNull(missing.challenge(), "challenge on $status")
                    assertFalse(missing.registerPushToken("token"), "register on $status")
                    assertFalse(missing.verify("nonce", "token", null), "verify on $status")
                }
            assertFalse(loggedOut, "a signed-out device must not raise a logout")
        }
}
