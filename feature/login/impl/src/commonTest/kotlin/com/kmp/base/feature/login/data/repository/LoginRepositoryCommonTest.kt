package com.kmp.base.feature.login.data.repository

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.repository.BaseRepository
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.model.LoginResponse
import com.kmp.base.feature.login.data.remote.LoginRemoteDataSource
import com.kmp.base.feature.user.api.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

import io.ktor.client.engine.mock.respond

/**
 * Platform-agnostic commonTest for [LoginRepositoryImpl].
 * Verifies token persistence and DataResult mapping without Android dependencies.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LoginRepositoryCommonTest {

    private val testDispatcher = StandardTestDispatcher()

    // ── Fakes ────────────────────────────────────────────────────────────────

    private fun mockNetworkClient(status: io.ktor.http.HttpStatusCode, responseContent: String): com.kmp.base.core.network.NetworkClient {
        val engine = io.ktor.client.engine.mock.MockEngine { _ ->
            respond(
                content = responseContent,
                status = status,
                headers = io.ktor.http.headersOf(
                    io.ktor.http.HttpHeaders.ContentType,
                    io.ktor.http.ContentType.Application.Json.toString()
                )
            )
        }
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val authConfig = com.kmp.base.core.network.AuthConfig.EMPTY
        return com.kmp.base.core.network.NetworkClient(
            environment = com.kmp.base.core.network.Environment.DEMO,
            tokenProvider = FakeTokenProvider(),
            authConfig = authConfig,
            json = json,
            engine = engine
        )
    }

    private fun mockErrorNormalizer() = object : com.kmp.base.core.error.normalizer.ErrorNormalizer {
        override fun normalize(
            httpStatusCode: Int?,
            apiError: com.kmp.base.core.error.model.ApiError?,
            throwable: Throwable?
        ): com.kmp.base.core.error.model.ApiError {
            return com.kmp.base.core.error.model.ApiError(
                code = "UNKNOWN",
                messageKey = throwable?.message ?: "Unknown",
                severity = com.kmp.base.core.error.model.ErrorSeverity.CRITICAL,
                action = com.kmp.base.core.error.model.ErrorAction.NONE
            )
        }
    }

    private class FakeTokenProvider : TokenProvider {
        var accessToken: String? = null
        var refreshToken: String? = null
        override suspend fun updateAccessToken(newToken: String) { accessToken = newToken }
        override suspend fun updateRefreshToken(newToken: String) { refreshToken = newToken }
        override suspend fun getAccessToken(): String? = accessToken
        override suspend fun getRefreshToken(): String? = refreshToken
        override suspend fun clearTokens() { accessToken = null; refreshToken = null }
        override suspend fun notifyUnauthenticated() {}
    }

    private class FakeLocalStorage : LocalStorage {
        val data = mutableMapOf<String, String>()
        override suspend fun saveString(key: String, value: String) { data[key] = value }
        override suspend fun getString(key: String): String? = data[key]
        override suspend fun saveInt(key: String, value: Int) { data[key] = value.toString() }
        override suspend fun getInt(key: String): Int? = data[key]?.toIntOrNull()
        override suspend fun saveBoolean(key: String, value: Boolean) { data[key] = value.toString() }
        override suspend fun getBoolean(key: String): Boolean? = data[key]?.toBooleanStrictOrNull()
        override suspend fun saveLong(key: String, value: Long) { data[key] = value.toString() }
        override suspend fun getLong(key: String): Long? = data[key]?.toLongOrNull()
        override suspend fun remove(key: String) { data.remove(key) }
        override suspend fun clear() { data.clear() }
        override suspend fun exists(key: String): Boolean = data.containsKey(key)
    }

    private class FakeUserRepository : UserRepository {
        override suspend fun getProfile(id: String) = kotlinx.coroutines.flow.flowOf<DataResult<com.kmp.base.feature.user.api.User>>()
        override fun getUserFlow() = kotlinx.coroutines.flow.flowOf<com.kmp.base.feature.user.api.User?>(null)
        override suspend fun clearUserData() {}
    }

    // ── Tests ────────────────────────────────────────────────────────────────

    @Test
    fun `successful login stores access and refresh tokens`() = runTest(testDispatcher) {
        val fakeTokenProvider = FakeTokenProvider()
        val fakeStorage = FakeLocalStorage()
        val remoteDataSource = LoginRemoteDataSource(
            mockNetworkClient(io.ktor.http.HttpStatusCode.OK, """{"data": {"id":"u1","accessToken":"acc_token","refreshToken":"ref_token"}}"""),
            mockErrorNormalizer()
        )
        val repo = LoginRepositoryImpl(
            tokenProvider = fakeTokenProvider,
            loginRemoteDataSource = remoteDataSource,
            userRepository = FakeUserRepository(),
            localStorage = fakeStorage,
            ioDispatcher = testDispatcher,
        )

        val result = repo.login(LoginRequest("a@b.com", com.kmp.base.core.common.util.Secret.fromString("pass"))).first()

        assertIs<DataResult.Success<LoginResponse>>(result)
        assertEquals("acc_token", fakeTokenProvider.accessToken)
        assertEquals("ref_token", fakeTokenProvider.refreshToken)
    }

    @Test
    fun `failed login emits DataResult Error and does not store tokens`() = runTest(testDispatcher) {
        val fakeTokenProvider = FakeTokenProvider()
        val remoteDataSource = LoginRemoteDataSource(
            mockNetworkClient(io.ktor.http.HttpStatusCode.BadRequest, """{"error": {"messageKey":"Network error"}}"""),
            mockErrorNormalizer()
        )
        val repo = LoginRepositoryImpl(
            tokenProvider = fakeTokenProvider,
            loginRemoteDataSource = remoteDataSource,
            userRepository = FakeUserRepository(),
            localStorage = FakeLocalStorage(),
            ioDispatcher = testDispatcher,
        )

        val result = repo.login(LoginRequest("a@b.com", com.kmp.base.core.common.util.Secret.fromString("pass"))).first()

        assertIs<DataResult.Error>(result)
        assertEquals(null, fakeTokenProvider.accessToken)
        assertEquals(null, fakeTokenProvider.refreshToken)
    }

    @Test
    fun `successful login stores userId in local storage`() = runTest(testDispatcher) {
        val fakeStorage = FakeLocalStorage()
        val remoteDataSource = LoginRemoteDataSource(
            mockNetworkClient(io.ktor.http.HttpStatusCode.OK, """{"data": {"id":"user-99","accessToken":"a","refreshToken":"r"}}"""),
            mockErrorNormalizer()
        )
        val repo = LoginRepositoryImpl(
            tokenProvider = FakeTokenProvider(),
            loginRemoteDataSource = remoteDataSource,
            userRepository = FakeUserRepository(),
            localStorage = fakeStorage,
            ioDispatcher = testDispatcher,
        )

        repo.login(LoginRequest("a@b.com", com.kmp.base.core.common.util.Secret.fromString("pass"))).first()

        // userId key is stored via setUserId extension
        assertEquals("user-99", fakeStorage.getString("user_id"))
    }
}
