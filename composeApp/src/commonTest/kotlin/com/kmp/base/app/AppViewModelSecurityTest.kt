package com.kmp.base.app

import kotlinx.coroutines.flow.first
import com.kmp.base.core.common.mvi.GlobalMviEvent
import com.kmp.base.core.common.mvi.GlobalMviEvents
import com.kmp.base.core.common.util.SessionManager
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource
import com.kmp.base.core.common.auth.AppLockManager
import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.auth.BiometricResult
import com.kmp.base.core.common.security.AttestationResult
import com.kmp.base.core.common.security.DeviceAttestor
import com.kmp.base.core.common.security.EncryptionKeyProvider
import com.kmp.base.core.common.security.SecurityChecker
import com.kmp.base.core.common.security.SecurityThreat
import com.kmp.base.core.database.DatabaseManager
import com.kmp.base.core.database.RoomDatabaseFactory
import com.kmp.base.core.feature.Feature
import com.kmp.base.core.feature.FeatureToggleService
import com.kmp.base.feature.settings.data.model.AppLanguage
import com.kmp.base.feature.settings.data.model.AppTheme
import com.kmp.base.feature.settings.data.repository.SettingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelSecurityTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeBiometricAuthManager : BiometricAuthManager {
        override suspend fun isAvailable() = false

        override suspend fun authenticate(
            title: String,
            subtitle: String,
            cryptoObject: Any?
        ) = BiometricResult.Error("test")
    }

    private class ScriptedAuth(
        var available: Boolean,
        var result: BiometricResult = BiometricResult.Success
    ) : BiometricAuthManager {
        override suspend fun isAvailable() = available

        override suspend fun authenticate(
            title: String,
            subtitle: String,
            cryptoObject: Any?
        ) = result
    }

    private class FakeSession : SessionManager {
        override var isLoggedIn = true
        override val userId: String? = "u"

        override fun onLoginSuccess(userId: String?) {
            isLoggedIn = true
        }

        override suspend fun logout() {
            isLoggedIn = false
        }
    }

    private class FakeSettingRepository : SettingRepository {
        override val appTheme: StateFlow<AppTheme> = MutableStateFlow(AppTheme.LIGHT)
        override val appLanguage: StateFlow<AppLanguage> = MutableStateFlow(AppLanguage.ENGLISH)

        override suspend fun changeTheme(newTheme: AppTheme) {
            // No-op for testing
        }

        override suspend fun changeLanguage(newLang: AppLanguage) {
            // No-op for testing
        }

        override suspend fun getTheme(): AppTheme? = AppTheme.LIGHT

        override suspend fun getLanguage(): AppLanguage? = AppLanguage.ENGLISH
    }

    private class FakeSecurityChecker(
        private val threats: List<SecurityThreat>
    ) : SecurityChecker() {
        override fun detectThreats() = threats

        override fun isCompromised() = threats.isNotEmpty()
    }

    private class FakeDeviceAttestor(
        private val result: AttestationResult
    ) : DeviceAttestor() {
        override suspend fun requestAttestation(nonce: String) = result
    }

    private class FakeAttestationGateway(
        private val nonce: String? = "server-nonce"
    ) : com.kmp.base.security.AttestationGateway {
        val verified = mutableListOf<Pair<String, String>>()

        override suspend fun challenge() = nonce

        override suspend fun verify(
            nonce: String,
            token: String,
            keyId: String?
        ): Boolean {
            verified += nonce to token
            return true
        }
    }

    private class FakeRoomDatabaseFactory : RoomDatabaseFactory {
        override fun createBuilder(
            encryptionKey: ByteArray,
            isProd: Boolean
        ) = throw UnsupportedOperationException("Not used in security tests")

        override fun deleteDatabase() {
            // No-op for testing
        }
    }

    private class FakeEncryptionKeyProvider : EncryptionKeyProvider {
        override suspend fun getDatabaseKey() = ByteArray(32)

        // Distinct from the database key, mirroring the HKDF domain separation in
        // SecureEncryptionKeyProvider — a fake returning the same bytes for both would hide
        // exactly the bug that separation exists to prevent.
        override suspend fun getFieldEncryptionKey() = ByteArray(32) { 1 }
    }

    private class FakeFeatureToggleService : FeatureToggleService {
        override fun isEnabled(feature: Feature) = false

        override suspend fun refresh() = false
    }

    private class FakeBuildConfiguration : com.kmp.base.core.logger.BuildConfiguration {
        override val isDebug: Boolean = true
        override val versionName: String = "1.0.0"
        override val buildNumber: String = "1"
    }

    private fun fakePerformanceMonitor() =
        com.kmp.base.core.telemetry.PerformanceMonitor(
            profiler = object : com.kmp.base.core.telemetry.FrameProfiler {
                override fun start() { /* No-op */ }

                override fun stop() { /* No-op */ }

                override val frameTimeFlow = MutableSharedFlow<Double>().asSharedFlow()
            },
            appScope = CoroutineScope(testDispatcher)
        )

    private fun fakeDatabaseManager() =
        DatabaseManager(
            factory = FakeRoomDatabaseFactory(),
            keyProvider = FakeEncryptionKeyProvider(),
            appScope = CoroutineScope(testDispatcher),
            isProd = false
        )

    @BeforeTest fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun lockViewModel(
        auth: BiometricAuthManager,
        session: SessionManager,
        lockManager: AppLockManager
    ) = AppViewModel(
        fakeDatabaseManager(),
        auth,
        FakeSettingRepository(),
        FakeSecurityChecker(emptyList()),
        FakeDeviceAttestor(AttestationResult.Unavailable),
        FakeAttestationGateway(),
        FakeFeatureToggleService(),
        lockManager,
        fakePerformanceMonitor(),
        FakeBuildConfiguration(),
        sessionManager = session,
        ioDispatcher = testDispatcher,
        pendingWork = { waitingTransfers },
    )

    private var waitingTransfers = 0

    @Test
    fun `a session that ends with transfers waiting tells the user they are lost`() =
        runTest(testDispatcher) {
            val messages = mutableListOf<GlobalMviEvent>()
            val collecting = launch { GlobalMviEvents.events.collect { messages += it } }
            val session = FakeSession()
            val viewModel = lockViewModel(ScriptedAuth(available = false), session, AppLockManager())
            viewModel.endSession()
            advanceUntilIdle()
            assertEquals(emptyList(), messages.filterIsInstance<GlobalMviEvent.ShowSystemMessage>())

            waitingTransfers = 1
            viewModel.endSession()
            advanceUntilIdle()
            collecting.cancel()
            assertFalse(session.isLoggedIn)
            assertEquals(
                listOf("error_pending_transfers_lost"),
                messages.filterIsInstance<GlobalMviEvent.ShowSystemMessage>().map { it.message },
            )
        }

    @Test
    fun `a restored session starts locked only if the device can authenticate`() =
        runTest(testDispatcher) {
            val locked = lockViewModel(ScriptedAuth(available = true), FakeSession(), AppLockManager())
            val open = lockViewModel(ScriptedAuth(available = false), FakeSession(), AppLockManager())
            advanceUntilIdle()

            assertTrue(locked.isLocked.value)
            assertFalse(open.isLocked.value)
        }

    @Test
    fun `a restored session is locked before the splash ends`() =
        runTest(testDispatcher) {
            val viewModel = lockViewModel(ScriptedAuth(available = true), FakeSession(), AppLockManager())
            viewModel.isInitializing.first { initializing -> !initializing }

            assertTrue(viewModel.isLocked.value)
        }

    @Test
    fun `resuming after the timeout does not lock a device that cannot authenticate`() =
        runTest(testDispatcher) {
            val time = TestTimeSource()
            val viewModel = lockViewModel(
                ScriptedAuth(available = false),
                FakeSession(),
                AppLockManager(timeSource = time)
            )
            viewModel.onAppBackground()
            time += 10.minutes
            viewModel.onAppForeground()
            advanceUntilIdle()

            assertFalse(viewModel.isLocked.value)
        }

    @Test
    fun `unlock signs out when the device can no longer authenticate`() =
        runTest(testDispatcher) {
            val auth = ScriptedAuth(available = true, result = BiometricResult.NotAvailable)
            val session = FakeSession()
            val viewModel = lockViewModel(auth, session, AppLockManager())
            advanceUntilIdle()

            viewModel.unlockApp(title = "Unlock", subtitle = "Confirm")
            advanceUntilIdle()

            assertFalse(session.isLoggedIn)
            assertFalse(viewModel.isLocked.value)
        }

    @Test
    fun `no threats - securityThreats flow is never emitted`() =
        runTest(testDispatcher) {
            val viewModel = AppViewModel(
                fakeDatabaseManager(),
                FakeBiometricAuthManager(),
                FakeSettingRepository(),
                FakeSecurityChecker(emptyList()),
                FakeDeviceAttestor(AttestationResult.Unavailable),
                FakeAttestationGateway(),
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration(),
                ioDispatcher = testDispatcher,
            )

            val received = mutableListOf<List<SecurityThreat>>()
            val job = launch { viewModel.securityThreats.collect { received += it } }
            advanceUntilIdle()
            job.cancel()

            assertTrue(received.isEmpty(), "No threats should not emit anything")
        }

    @Test
    fun `threats detected - securityThreats emits the correct list`() =
        runTest(testDispatcher) {
            val threats = listOf(SecurityThreat.ROOT_BINARY_FOUND, SecurityThreat.DEBUGGER_ATTACHED)
            val viewModel = AppViewModel(
                fakeDatabaseManager(),
                FakeBiometricAuthManager(),
                FakeSettingRepository(),
                FakeSecurityChecker(threats),
                FakeDeviceAttestor(AttestationResult.Unavailable),
                FakeAttestationGateway(),
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration(),
                ioDispatcher = testDispatcher,
            )

            val received = mutableListOf<List<SecurityThreat>>()
            val job = launch { viewModel.securityThreats.collect { received += it } }
            advanceUntilIdle()
            job.cancel()

            assertTrue(received.isNotEmpty(), "Expected securityThreats to emit when threats are present")
            assertEquals(threats, received.first())
        }

    @Test
    fun `an attestation token is sent to the server with its challenge`() =
        runTest(testDispatcher) {
            val gateway = FakeAttestationGateway()
            AppViewModel(
                fakeDatabaseManager(),
                FakeBiometricAuthManager(),
                FakeSettingRepository(),
                FakeSecurityChecker(emptyList()),
                FakeDeviceAttestor(AttestationResult.Success("fake-token")),
                gateway,
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration(),
                ioDispatcher = testDispatcher,
            )
            advanceUntilIdle()

            assertEquals(listOf("server-nonce" to "fake-token"), gateway.verified)
        }

    @Test
    fun `without a server challenge nothing is attested`() =
        runTest(testDispatcher) {
            val gateway = FakeAttestationGateway(nonce = null)
            AppViewModel(
                fakeDatabaseManager(),
                FakeBiometricAuthManager(),
                FakeSettingRepository(),
                FakeSecurityChecker(emptyList()),
                FakeDeviceAttestor(AttestationResult.Success("fake-token")),
                gateway,
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration(),
                ioDispatcher = testDispatcher,
            )
            advanceUntilIdle()

            assertTrue(gateway.verified.isEmpty())
        }

    @Test
    fun `attestation failure is handled gracefully without crash`() =
        runTest(testDispatcher) {
            val viewModel = AppViewModel(
                fakeDatabaseManager(),
                FakeBiometricAuthManager(),
                FakeSettingRepository(),
                FakeSecurityChecker(emptyList()),
                FakeDeviceAttestor(AttestationResult.Failure("service unavailable")),
                FakeAttestationGateway(),
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration(),
                ioDispatcher = testDispatcher,
            )
            advanceUntilIdle()
            assertTrue(true)
        }

    @Test
    fun `a link posted before the view model exists still reaches it`() =
        runTest(testDispatcher) {
            // iOS cold start: onOpenURL fires before the Compose tree (and its AppViewModel) exists.
            val inbox = DeepLinkInbox()
            inbox.post("kmpbase://market")

            val viewModel = AppViewModel(
                fakeDatabaseManager(),
                FakeBiometricAuthManager(),
                FakeSettingRepository(),
                FakeSecurityChecker(emptyList()),
                FakeDeviceAttestor(AttestationResult.Unavailable),
                FakeAttestationGateway(),
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration(),
                deepLinkInbox = inbox,
                ioDispatcher = testDispatcher,
            )
            advanceUntilIdle()

            assertEquals(com.kmp.base.core.navigation.DeepLinkRoute.Market, viewModel.pendingDeepLink.value)
            kotlin.test.assertNull(inbox.pending.value, "the inbox must be emptied once delivered")
        }
}
