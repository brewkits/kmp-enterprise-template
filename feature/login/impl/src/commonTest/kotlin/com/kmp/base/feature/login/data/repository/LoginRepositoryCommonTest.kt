package com.kmp.base.feature.login.data.repository

import io.ktor.http.HttpStatusCode
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.model.LoginResponse
import com.kmp.base.feature.login.data.remote.LoginRemoteDataSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

import io.ktor.client.engine.mock.respond

@OptIn(ExperimentalCoroutinesApi::class)
class LoginRepositoryCommonTest {
    private val testDispatcher = StandardTestDispatcher()

    private fun mockNetworkClient(
        status: io.ktor.http.HttpStatusCode,
        responseContent: String
    ): com.kmp.base.core.network.NetworkClient {
        val engine = io.ktor.client.engine.mock.MockEngine { _ ->
            respond(
                content = responseContent,
                status = status,
                headers = io.ktor.http.headersOf(
                    io.ktor.http.HttpHeaders.ContentType,
                    io.ktor.http.ContentType.Application.Json
                        .toString()
                )
            )
        }
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        return com.kmp.base.core.network.NetworkClient(
            environment = com.kmp.base.core.network.Environment.DEMO,
            tokenProvider = object : TokenProvider {
                override suspend fun updateAccessToken(newToken: String) = Unit

                override suspend fun updateRefreshToken(newToken: String) = Unit

                override suspend fun getAccessToken(): String? = null

                override suspend fun getRefreshToken(): String? = null

                override suspend fun clearTokens() = Unit

                override suspend fun notifyUnauthenticated() = Unit
            },
            authConfig = com.kmp.base.core.network.AuthConfig.EMPTY,
            json = json,
            engine = engine
        )
    }

    private fun mockErrorNormalizer() =
        object : com.kmp.base.core.error.normalizer.ErrorNormalizer {
            override fun normalize(
                httpStatusCode: Int?,
                apiError: com.kmp.base.core.error.model.ApiError?,
                throwable: Throwable?
            ): com.kmp.base.core.error.model.ApiError =
                com.kmp.base.core.error.model.ApiError(
                    code = "UNKNOWN",
                    messageKey = throwable?.message ?: "Unknown",
                    severity = com.kmp.base.core.error.model.ErrorSeverity.CRITICAL,
                    action = com.kmp.base.core.error.model.ErrorAction.NONE
                )
        }

    @Test
    fun `successful login returns DataResult Success`() =
        runTest(testDispatcher) {
            val remoteDataSource = LoginRemoteDataSource(
                mockNetworkClient(
                    HttpStatusCode.OK,
                    """{"data": {"id":"u1","accessToken":"acc_token","refreshToken":"ref_token"}}"""
                ),
                mockErrorNormalizer()
            )
            val repo = LoginRepositoryImpl(
                loginRemoteDataSource = remoteDataSource,
                ioDispatcher = testDispatcher,
            )

            val result = repo
                .login(
                    LoginRequest(
                        "a@b.com",
                        com.kmp.base.core.common.util.Secret
                            .fromString("pass")
                    )
                ).first()

            assertIs<DataResult.Success<LoginResponse>>(result)
        }

    @Test
    fun `failed login emits DataResult Error`() =
        runTest(testDispatcher) {
            val remoteDataSource = LoginRemoteDataSource(
                mockNetworkClient(HttpStatusCode.BadRequest, """{"error": {"messageKey":"Network error"}}"""),
                mockErrorNormalizer()
            )
            val repo = LoginRepositoryImpl(
                loginRemoteDataSource = remoteDataSource,
                ioDispatcher = testDispatcher,
            )

            val result = repo
                .login(
                    LoginRequest(
                        "a@b.com",
                        com.kmp.base.core.common.util.Secret
                            .fromString("pass")
                    )
                ).first()

            assertIs<DataResult.Error>(result)
        }
}
