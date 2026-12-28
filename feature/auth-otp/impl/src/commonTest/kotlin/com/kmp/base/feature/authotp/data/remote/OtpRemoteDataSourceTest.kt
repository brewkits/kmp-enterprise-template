package com.kmp.base.feature.authotp.data.remote

import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.TokenProvider
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class OtpRemoteDataSourceTest {
    private object NoTokens : TokenProvider {
        override suspend fun getAccessToken(): String? = null

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken(): String? = null

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val sent = mutableListOf<Pair<String, String>>()

    private fun source(response: String): OtpRemoteDataSource {
        val engine = MockEngine { request ->
            sent += request.url.encodedPath to (request.body as TextContent).text
            val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            respond(response, HttpStatusCode.OK, headers)
        }
        val client = NetworkClient(Environment.DEMO, NoTokens, AuthConfig.EMPTY, Json, engine)
        return OtpRemoteDataSource(client, ConfigurableErrorNormalizer())
    }

    @Test
    fun `each call posts its payload to its endpoint`() =
        runTest {
            val source = source("""{"data": null}""")

            source.sendSmsOtp("+84900000000")
            source.resendOtp("session")
            source.confirmTotpEnrollment("u", "secret", "123456")

            assertEquals(
                listOf(
                    "/v1/auth/otp/sms/send" to """{"phoneNumber":"+84900000000"}""",
                    "/v1/auth/otp/resend" to """{"sessionToken":"session"}""",
                    "/v1/auth/totp/confirm" to """{"userId":"u","secret":"secret","code":"123456"}"""
                ),
                sent
            )
        }

    @Test
    fun `verification returns the upgrade token`() =
        runTest {
            val result = source("""{"data": {"upgradeToken": "t", "userId": "u"}}""").verifyOtp("123456", "s")

            assertIs<NetworkResult.Success<*>>(result)
            assertEquals("t", (result.data as com.kmp.base.feature.authotp.api.OtpVerifyResult).upgradeToken)
        }

    @Test
    fun `enrollment returns the secret to show`() =
        runTest {
            val result = source("""{"data": {"secret": "ABC", "qrUri": "otpauth://x"}}""").generateTotpSecret("u")

            assertIs<NetworkResult.Success<*>>(result)
            assertEquals("ABC", (result.data as com.kmp.base.feature.authotp.api.TotpEnrollment).secret)
        }
}
