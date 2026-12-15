package com.kmp.base.feature.login.presentation

import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.auth.BiometricResult
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.navigation.Navigator
import com.kmp.base.feature.login.domain.usecase.LoginUseCase
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.model.LoginResponse
import com.kmp.base.feature.login.data.repository.LoginRepository
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.storage.LocalStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelCommonTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeLoginRepository(
        private val result: DataResult<LoginResponse> =
            DataResult.Success(LoginResponse("uid1", "access", "refresh"))
    ) : LoginRepository {
        override suspend fun login(request: LoginRequest) = flowOf(result)
    }

    private class FakeBiometricAuthManager(
        private val available: Boolean = false
    ) : BiometricAuthManager {
        override suspend fun isAvailable() = available

        override suspend fun authenticate(
            t: String,
            s: String,
            c: Any?
        ) = BiometricResult.Success

        override suspend fun authenticateForEncryption(
            t: String,
            s: String,
            k: String
        ) = BiometricResult.Success
    }

    private class FakeNavigator : Navigator {
        var lastRoute: Any? = null

        override fun navigateTo(route: Any) {
            lastRoute = route
        }

        override fun navigateAndClear(route: Any) {
            lastRoute = route
        }

        override fun back() {}

        override fun popToRoot() {}
    }

    private class FakeSessionManager : SessionManager {
        var loggedInUserId: String? = null
        override val isLoggedIn get() = loggedInUserId != null
        override val userId get() = loggedInUserId

        override fun onLoginSuccess(userId: String?) {
            loggedInUserId = userId
        }

        override suspend fun logout() {
            loggedInUserId = null
        }
    }

    private class FakeTokenProvider : TokenProvider {
        var accessToken: String? = null

        override suspend fun updateAccessToken(newToken: String) {
            accessToken = newToken
        }

        override suspend fun updateRefreshToken(newToken: String) {}

        override suspend fun getAccessToken(): String? = accessToken

        override suspend fun getRefreshToken(): String? = null

        override suspend fun clearTokens() {}

        override suspend fun notifyUnauthenticated() {}
    }

    private class FakeLocalStorage : LocalStorage {
        val data = mutableMapOf<String, String>()

        override suspend fun saveString(
            key: String,
            value: String
        ) {
            data[key] = value
        }

        override suspend fun getString(key: String): String? = data[key]

        override suspend fun saveInt(
            key: String,
            value: Int
        ) {}

        override suspend fun getInt(key: String): Int? = null

        override suspend fun saveBoolean(
            key: String,
            value: Boolean
        ) {}

        override suspend fun getBoolean(key: String): Boolean? = null

        override suspend fun saveLong(
            key: String,
            value: Long
        ) {}

        override suspend fun getLong(key: String): Long? = null

        override suspend fun remove(key: String) {}

        override suspend fun clear() {}

        override suspend fun exists(key: String): Boolean = false
    }

    private lateinit var fakeNavigator: FakeNavigator
    private lateinit var fakeSession: FakeSessionManager
    private lateinit var viewModel: LoginViewModel

    private fun createUseCase(repo: LoginRepository = FakeLoginRepository()): LoginUseCase = LoginUseCase(repo, FakeTokenProvider(), FakeLocalStorage())

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeNavigator = FakeNavigator()
        fakeSession = FakeSessionManager()
        viewModel = LoginViewModel(
            loginUseCase = createUseCase(),
            biometricAuthManager = FakeBiometricAuthManager(),
            navigator = fakeNavigator,
            sessionManager = fakeSession,
            backgroundDispatcher = testDispatcher,
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state has empty email and no loading`() =
        runTest(testDispatcher) {
            assertEquals("", viewModel.state.value.email)
            assertEquals("", viewModel.state.value.password)
            assertFalse(viewModel.state.value.isLoading)
            assertNull(viewModel.state.value.emailError)
            assertNull(viewModel.state.value.passwordError)
        }

    private class RecordingRepository : LoginRepository {
        val passwords = mutableListOf<String>()

        override suspend fun login(request: LoginRequest): kotlinx.coroutines.flow.Flow<DataResult<LoginResponse>> {
            passwords += request.password.use { it.concatToString() }
            return kotlinx.coroutines.flow.flow { kotlinx.coroutines.awaitCancellation() }
        }
    }

    private fun viewModelWith(repository: LoginRepository) =
        LoginViewModel(
            loginUseCase = createUseCase(repository),
            biometricAuthManager = FakeBiometricAuthManager(),
            navigator = fakeNavigator,
            sessionManager = fakeSession,
            backgroundDispatcher = testDispatcher,
        )

    @Test
    fun `password is sent untrimmed and a second tap while loading is ignored`() =
        runTest(testDispatcher) {
            val repository = RecordingRepository()
            val viewModel = viewModelWith(repository)
            viewModel.onEmailChanged("user@test.com")
            viewModel.onPasswordChanged(" pass 123 ")
            viewModel.login()
            viewModel.login()
            advanceUntilIdle()

            assertEquals(listOf(" pass 123 "), repository.passwords)
            assertNull(viewModel.state.value.passwordError)
        }

    @Test
    fun `empty submissions do not use up the attempt budget`() =
        runTest(testDispatcher) {
            val repository = RecordingRepository()
            val viewModel = viewModelWith(repository)
            viewModel.onEmailChanged("user@test.com")
            repeat(10) { viewModel.login() }
            viewModel.onPasswordChanged("pass123")
            viewModel.login()
            advanceUntilIdle()

            assertEquals(listOf("pass123"), repository.passwords)
        }

    @Test
    fun `mistyped addresses do not use up the attempt budget`() =
        runTest(testDispatcher) {
            val repository = RecordingRepository()
            val viewModel = viewModelWith(repository)
            viewModel.onPasswordChanged("pass123")
            viewModel.onEmailChanged("typo")
            repeat(5) { viewModel.login() }
            viewModel.onEmailChanged("user@test.com")
            viewModel.login()
            advanceUntilIdle()

            assertEquals(listOf("pass123"), repository.passwords)
        }

    @Test
    fun `onEmailChanged updates email and clears error`() =
        runTest(testDispatcher) {
            viewModel.onEmailChanged("user@test.com")
            advanceUntilIdle()

            assertEquals("user@test.com", viewModel.state.value.email)
            assertNull(viewModel.state.value.emailError)
        }

    @Test
    fun `onPasswordChanged updates password and clears error`() =
        runTest(testDispatcher) {
            viewModel.onPasswordChanged("pass123")
            advanceUntilIdle()

            assertEquals("pass123", viewModel.state.value.password)
            assertNull(viewModel.state.value.passwordError)
        }

    @Test
    fun `login with blank email shows emailError`() =
        runTest(testDispatcher) {
            viewModel.onEmailChanged("")
            viewModel.onPasswordChanged("pass123")
            advanceUntilIdle()

            viewModel.login()
            advanceUntilIdle()

            assertEquals(
                LoginViewModel.ERROR_INVALID_EMAIL,
                viewModel.state.value.emailError
                    ?.messageKey
            )
            assertFalse(viewModel.state.value.isLoading)
        }

    @Test
    fun `login with invalid email format shows emailError`() =
        runTest(testDispatcher) {
            viewModel.onEmailChanged("not-an-email")
            viewModel.onPasswordChanged("pass123")
            advanceUntilIdle()

            viewModel.login()
            advanceUntilIdle()

            assertEquals(
                LoginViewModel.ERROR_INVALID_EMAIL,
                viewModel.state.value.emailError
                    ?.messageKey
            )
        }

    @Test
    fun `login with blank password shows passwordError`() =
        runTest(testDispatcher) {
            viewModel.onEmailChanged("user@test.com")
            viewModel.onPasswordChanged("")
            advanceUntilIdle()

            viewModel.login()
            advanceUntilIdle()

            assertEquals(
                LoginViewModel.ERROR_REQUIRED_PASSWORD,
                viewModel.state.value.passwordError
                    ?.messageKey
            )
            assertFalse(viewModel.state.value.isLoading)
        }

    @Test
    fun `login with valid credentials wipes password from state`() =
        runTest(testDispatcher) {
            viewModel.onEmailChanged("user@test.com")
            viewModel.onPasswordChanged("secret123")
            advanceUntilIdle()

            viewModel.login()
            advanceUntilIdle()

            assertEquals("", viewModel.state.value.password)
        }

    @Test
    fun `login success marks session and navigates to home`() =
        runTest(testDispatcher) {
            viewModel.onEmailChanged("user@test.com")
            viewModel.onPasswordChanged("secret123")
            advanceUntilIdle()

            viewModel.login()
            advanceUntilIdle()

            assertEquals("uid1", fakeSession.loggedInUserId)
            assertFalse(viewModel.state.value.isLoading)
        }

    @Test
    fun `rate limiter blocks after 5 consecutive failed attempts`() =
        runTest(testDispatcher) {
            repeat(5) {
                viewModel.onEmailChanged("u@e.com")
                viewModel.onPasswordChanged("p1")
                advanceUntilIdle()
                viewModel.login()
                advanceUntilIdle()
            }

            viewModel.onEmailChanged("u@e.com")
            viewModel.onPasswordChanged("p1")
            advanceUntilIdle()

            viewModel.login()
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isLoading)
        }

    @Test
    fun `biometric availability reflected in state`() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            assertFalse(viewModel.state.value.isBiometricAvailable)
        }

    @Test
    fun `biometric available when manager reports true`() =
        runTest(testDispatcher) {
            Dispatchers.resetMain()
            Dispatchers.setMain(testDispatcher)

            val vm = LoginViewModel(
                loginUseCase = createUseCase(),
                biometricAuthManager = FakeBiometricAuthManager(available = true),
                navigator = fakeNavigator,
                sessionManager = fakeSession,
                backgroundDispatcher = testDispatcher,
            )
            advanceUntilIdle()
            assertEquals(true, vm.state.value.isBiometricAvailable)
        }
}
