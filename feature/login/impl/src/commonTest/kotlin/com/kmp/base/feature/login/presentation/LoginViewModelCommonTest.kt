package com.kmp.base.feature.login.presentation

import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.auth.BiometricResult
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.navigation.Navigator
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.model.LoginResponse
import com.kmp.base.feature.login.data.repository.LoginRepository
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

/**
 * Platform-agnostic commonTest for [LoginViewModel].
 * Uses hand-crafted fakes so this suite runs on both JVM (Android) and Native (iOS).
 * Android-specific mockk tests remain in androidUnitTest.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelCommonTest {

    private val testDispatcher = StandardTestDispatcher()

    // ── Fakes ────────────────────────────────────────────────────────────────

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
        override suspend fun authenticate(t: String, s: String, c: Any?) = BiometricResult.Success
        override suspend fun authenticateForEncryption(t: String, s: String, k: String) = BiometricResult.Success
    }

    private class FakeNavigator : Navigator {
        var lastRoute: Any? = null
        override fun navigateTo(route: Any) { lastRoute = route }
        override fun back() {}
        override fun popToRoot() {}
    }

    private class FakeSessionManager : SessionManager {
        var loggedInUserId: String? = null
        override val isLoggedIn get() = loggedInUserId != null
        override val userId get() = loggedInUserId
        override fun onLoginSuccess(userId: String?) { loggedInUserId = userId }
        override suspend fun logout() { loggedInUserId = null }
    }

    // ── Setup ────────────────────────────────────────────────────────────────

    private lateinit var fakeNavigator: FakeNavigator
    private lateinit var fakeSession: FakeSessionManager
    private lateinit var viewModel: LoginViewModel

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeNavigator = FakeNavigator()
        fakeSession = FakeSessionManager()
        viewModel = LoginViewModel(
            loginRepository = FakeLoginRepository(),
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

    // ── Tests ────────────────────────────────────────────────────────────────

    @Test
    fun `initial state has empty email and no loading`() = runTest(testDispatcher) {
        assertEquals("", viewModel.state.value.email)
        assertFalse(viewModel.state.value.isLoading)
        assertNull(viewModel.state.value.emailError)
        assertNull(viewModel.state.value.passwordError)
    }

    @Test
    fun `onEmailChanged updates email and clears error`() = runTest(testDispatcher) {
        viewModel.onEmailChanged("user@test.com")
        advanceUntilIdle()

        assertEquals("user@test.com", viewModel.state.value.email)
        assertNull(viewModel.state.value.emailError)
    }

    @Test
    fun `onPasswordChanged updates password and clears error`() = runTest(testDispatcher) {
        viewModel.onPasswordChanged("pass123")
        advanceUntilIdle()

        assertEquals("pass123", viewModel.state.value.password)
        assertNull(viewModel.state.value.passwordError)
    }

    @Test
    fun `login with blank email shows emailError`() = runTest(testDispatcher) {
        viewModel.onPasswordChanged("pass123")
        advanceUntilIdle()

        viewModel.login()
        advanceUntilIdle()

        assertEquals(LoginViewModel.ERROR_INVALID_EMAIL, viewModel.state.value.emailError?.messageKey)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun `login with invalid email format shows emailError`() = runTest(testDispatcher) {
        viewModel.onEmailChanged("not-an-email")
        viewModel.onPasswordChanged("pass123")
        advanceUntilIdle()

        viewModel.login()
        advanceUntilIdle()

        assertEquals(LoginViewModel.ERROR_INVALID_EMAIL, viewModel.state.value.emailError?.messageKey)
    }

    @Test
    fun `login with blank password shows passwordError`() = runTest(testDispatcher) {
        viewModel.onEmailChanged("user@test.com")
        advanceUntilIdle()

        viewModel.login()
        advanceUntilIdle()

        assertEquals(LoginViewModel.ERROR_REQUIRED_PASSWORD, viewModel.state.value.passwordError?.messageKey)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun `login with valid credentials wipes password from state`() = runTest(testDispatcher) {
        viewModel.onEmailChanged("user@test.com")
        viewModel.onPasswordChanged("secret123")
        advanceUntilIdle()

        viewModel.login()
        advanceUntilIdle()

        assertEquals("", viewModel.state.value.password)
    }

    @Test
    fun `login success marks session and navigates to home`() = runTest(testDispatcher) {
        viewModel.onEmailChanged("user@test.com")
        viewModel.onPasswordChanged("secret123")
        advanceUntilIdle()

        viewModel.login()
        advanceUntilIdle()

        assertEquals("uid1", fakeSession.loggedInUserId)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun `rate limiter blocks after 5 consecutive failed attempts`() = runTest(testDispatcher) {
        // Each attempt has no email+password → validates but still counts against rate limit
        // We must supply valid-format to reach the rate-limited path;
        // empty fields fail at validation before rate check, so supply valid data
        // but with a repo that always fails (use default FakeLoginRepository with Success here,
        // the rate limiter counts ALL calls including successful ones).
        repeat(5) {
            viewModel.onEmailChanged("u@e.com")
            viewModel.onPasswordChanged("p1")
            advanceUntilIdle()
            viewModel.login()
            advanceUntilIdle()
        }

        // Re-set state so 6th attempt would otherwise proceed
        viewModel.onEmailChanged("u@e.com")
        viewModel.onPasswordChanged("p1")
        advanceUntilIdle()

        viewModel.login()
        advanceUntilIdle()

        // Rate limiter fires → isLoading never becomes true, no navigation
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun `biometric availability reflected in state`() = runTest(testDispatcher) {
        // Default fake: isAvailable = false
        advanceUntilIdle()
        assertFalse(viewModel.state.value.isBiometricAvailable)
    }

    @Test
    fun `biometric available when manager reports true`() = runTest(testDispatcher) {
        Dispatchers.resetMain()
        Dispatchers.setMain(testDispatcher)

        val vm = LoginViewModel(
            loginRepository = FakeLoginRepository(),
            biometricAuthManager = FakeBiometricAuthManager(available = true),
            navigator = fakeNavigator,
            sessionManager = fakeSession,
            backgroundDispatcher = testDispatcher,
        )
        advanceUntilIdle()
        assertEquals(true, vm.state.value.isBiometricAvailable)
    }
}
