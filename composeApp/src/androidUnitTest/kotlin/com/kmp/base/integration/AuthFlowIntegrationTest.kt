@file:OptIn(ExperimentalAtomicApi::class)

package com.kmp.base.integration

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.navigation.NavRoute
import com.kmp.base.core.navigation.Navigator
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.feature.login.domain.usecase.LoginUseCase
import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.model.LoginResponse
import com.kmp.base.feature.login.data.repository.LoginRepository
import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.auth.BiometricResult
import com.kmp.base.feature.login.presentation.LoginViewModel
import com.kmp.base.core.network.resilience.ClientSideRateLimiter
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Cross-module integration tests for the authentication flow.
 *
 * These tests exercise the full pipeline:
 *   LoginViewModel → LoginUseCase → LoginRepository → NetworkClient → TokenProvider → SessionManager → Navigator
 *
 * Using Ktor's MockEngine so no real network is needed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AuthFlowIntegrationTest {
    private val testDispatcher = StandardTestDispatcher()
    private val json = Json { ignoreUnknownKeys = true }

    private class FakeLocalStorage : LocalStorage {
        override suspend fun saveString(
            key: String,
            value: String
        ) { /* no-op */ }

        override suspend fun getString(key: String): String? = null

        override suspend fun saveInt(
            key: String,
            value: Int
        ) { /* no-op */ }

        override suspend fun getInt(key: String): Int? = null

        override suspend fun saveBoolean(
            key: String,
            value: Boolean
        ) { /* no-op */ }

        override suspend fun getBoolean(key: String): Boolean? = null

        override suspend fun saveLong(
            key: String,
            value: Long
        ) { /* no-op */ }

        override suspend fun getLong(key: String): Long? = null

        override suspend fun remove(key: String) { /* no-op */ }

        override suspend fun clear() { /* no-op */ }

        override suspend fun exists(key: String): Boolean = false
    }

    private class FakeTokenProvider : TokenProvider {
        var accessToken: String? = null
        var refreshToken: String? = null
        var clearCalled = false
        var notifyCalled = false

        override suspend fun getAccessToken() = accessToken

        override suspend fun getRefreshToken() = refreshToken

        override suspend fun updateAccessToken(token: String) {
            accessToken = token
        }

        override suspend fun updateRefreshToken(newToken: String) {
            refreshToken = newToken
        }

        override suspend fun clearTokens() {
            clearCalled = true
        }

        override suspend fun notifyUnauthenticated() {
            notifyCalled = true
        }
    }

    private class FakeSessionManager : SessionManager {
        var loginSuccessCalled = false
        var logoutCalled = false
        override val isLoggedIn get() = loginSuccessCalled && !logoutCalled
        override var userId: String? = null

        override fun onLoginSuccess(userId: String?) {
            loginSuccessCalled = true
            this.userId = userId
        }

        override suspend fun logout() {
            logoutCalled = true
        }
    }

    private class FakeNavigator : Navigator {
        val routes = mutableListOf<Any>()

        override fun navigateTo(route: Any) {
            routes += route
        }

        override fun navigateAndClear(route: Any) {
            routes += route
        }

        override fun back() {
            // No-op for testing
        }

        override fun popToRoot() {
            // No-op for testing
        }
    }

    private class FakeBiometric : BiometricAuthManager {
        override suspend fun isAvailable() = false

        override suspend fun authenticate(
            title: String,
            subtitle: String,
            cryptoObject: Any?
        ) = BiometricResult.Error("test")

        override suspend fun authenticateForEncryption(
            title: String,
            subtitle: String,
            keyName: String
        ) = BiometricResult.Error("test")
    }

    @Before fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After fun tearDown() {
        Dispatchers.resetMain()
    }

    // ── 1. Successful login stores tokens and marks session active ────────────

    @Test
    fun `login success - tokens stored and session activated`() =
        runTest {
            val tokenProvider = FakeTokenProvider()
            val sessionManager = FakeSessionManager()
            val navigator = FakeNavigator()
            val localStorage = FakeLocalStorage()

            val loginResponse = LoginResponse("user-1", "access-123", "refresh-456")
            val repo = object : LoginRepository {
                override suspend fun login(request: LoginRequest): Flow<DataResult<LoginResponse>> =
                    flowOf(
                        DataResult.Success(loginResponse)
                    )
            }

            val useCase = LoginUseCase(repo, tokenProvider, localStorage)
            val viewModel = LoginViewModel(useCase, FakeBiometric(), navigator, sessionManager, testDispatcher)
            viewModel.onEmailChanged("user@example.com")
            viewModel.onPasswordChanged("ValidPass1!")
            viewModel.login()
            advanceUntilIdle()

            assertTrue(sessionManager.loginSuccessCalled, "Session must be marked active after login")
            assertTrue(navigator.routes.any { it is NavRoute.Home }, "Must navigate to Home after login")
            assertEquals("access-123", tokenProvider.accessToken)
            assertEquals("refresh-456", tokenProvider.refreshToken)
        }

    // ── 2. Login failure keeps session inactive ───────────────────────────────

    @Test
    fun `login failure - session stays inactive`() =
        runTest {
            val tokenProvider = FakeTokenProvider()
            val sessionManager = FakeSessionManager()
            val navigator = FakeNavigator()
            val localStorage = FakeLocalStorage()

            val repo = object : LoginRepository {
                override suspend fun login(request: LoginRequest): Flow<DataResult<LoginResponse>> =
                    flowOf(
                        DataResult.Error(
                            com.kmp.base.core.error.model.ApiError(
                                messageKey = "invalid_credentials",
                                severity = com.kmp.base.core.error.model.ErrorSeverity.MEDIUM,
                                action = com.kmp.base.core.error.model.ErrorAction.NONE
                            )
                        )
                    )
            }

            val useCase = LoginUseCase(repo, tokenProvider, localStorage)
            val viewModel = LoginViewModel(useCase, FakeBiometric(), navigator, sessionManager, testDispatcher)
            viewModel.onEmailChanged("user@example.com")
            viewModel.onPasswordChanged("WrongPass!")
            viewModel.login()
            advanceUntilIdle()

            assertFalse(sessionManager.loginSuccessCalled, "Session must NOT be activated on login failure")
            assertFalse(navigator.routes.any { it is NavRoute.Home }, "Must NOT navigate to Home on login failure")
        }

    // ── 3. Rate limiter blocks excessive login attempts ──────────────────────

    @Test
    fun `rate limiter blocks after 5 attempts`() =
        runTest {
            val tokenProvider = FakeTokenProvider()
            val sessionManager = FakeSessionManager()
            val navigator = FakeNavigator()
            val localStorage = FakeLocalStorage()
            val loginCallCount = AtomicInt(0)

            val repo = object : LoginRepository {
                override suspend fun login(request: LoginRequest): Flow<DataResult<LoginResponse>> {
                    loginCallCount.incrementAndFetch()
                    return flowOf(
                        DataResult.Error(
                            com.kmp.base.core.error.model.ApiError(
                                messageKey = "invalid_credentials",
                                severity = com.kmp.base.core.error.model.ErrorSeverity.MEDIUM,
                                action = com.kmp.base.core.error.model.ErrorAction.NONE
                            )
                        )
                    )
                }
            }

            val useCase = LoginUseCase(repo, tokenProvider, localStorage)
            val rateLimiter = ClientSideRateLimiter("login-test", maxAttempts = 5, windowMs = 300_000L)
            val viewModel = LoginViewModel(
                useCase,
                FakeBiometric(),
                navigator,
                sessionManager,
                testDispatcher,
                rateLimiter
            )

            // Re-supply password before each attempt: login() wipes it from state for security
            repeat(5) {
                viewModel.onEmailChanged("user@example.com")
                viewModel.onPasswordChanged("Pass!")
                viewModel.login()
                advanceUntilIdle()
            }

            // 6th attempt should be rate-limited (no need to set password — blocked before validation)
            viewModel.onEmailChanged("user@example.com")
            viewModel.onPasswordChanged("Pass!")
            viewModel.login()
            advanceUntilIdle()

            assertEquals(5, loginCallCount.load(), "6th attempt must be blocked by rate limiter")
        }

    // ── 4. Token refresh allows authenticated call after 401 ─────────────────

    @Test
    fun `network client token refresh - authenticated call succeeds after 401`() =
        runTest {
            val tokenProvider = FakeTokenProvider().apply {
                accessToken = "expired-token"
                refreshToken = "valid-refresh"
            }

            val mockEngine = MockEngine { request ->
                val path = request.url.pathSegments.lastOrNull() ?: ""
                when {
                    path == "refresh" -> {
                        respond(
                            """{"access_token":"new-access"}""",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json")
                        )
                    }

                    request.headers[HttpHeaders.Authorization] == "Bearer new-access" -> {
                        respond("protected-data", HttpStatusCode.OK)
                    }

                    else -> {
                        respond("", HttpStatusCode.Unauthorized, headersOf(HttpHeaders.WWWAuthenticate, "Bearer"))
                    }
                }
            }

            val networkClient = NetworkClient(
                environment = Environment.DEMO,
                tokenProvider = tokenProvider,
                authConfig = AuthConfig.EMPTY,
                json = json,
                engine = mockEngine,
            )

            val response = networkClient.client.get("/protected")
            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("new-access", tokenProvider.accessToken)
        }
}
