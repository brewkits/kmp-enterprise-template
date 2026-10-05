package com.kmp.base.app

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

        override suspend fun authenticateForEncryption(
            title: String,
            subtitle: String,
            keyName: String
        ) = BiometricResult.Error("test")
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

    @Test
    fun `no threats - securityThreats flow is never emitted`() =
        runTest(testDispatcher) {
            val viewModel = AppViewModel(
                fakeDatabaseManager(),
                FakeBiometricAuthManager(),
                FakeSettingRepository(),
                FakeSecurityChecker(emptyList()),
                FakeDeviceAttestor(AttestationResult.Unavailable),
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration()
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
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration()
            )

            val received = mutableListOf<List<SecurityThreat>>()
            val job = launch { viewModel.securityThreats.collect { received += it } }
            advanceUntilIdle()
            job.cancel()

            assertTrue(received.isNotEmpty(), "Expected securityThreats to emit when threats are present")
            assertEquals(threats, received.first())
        }

    @Test
    fun `attestation success is handled without crash`() =
        runTest(testDispatcher) {
            val viewModel = AppViewModel(
                fakeDatabaseManager(),
                FakeBiometricAuthManager(),
                FakeSettingRepository(),
                FakeSecurityChecker(emptyList()),
                FakeDeviceAttestor(AttestationResult.Success("fake-token")),
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration()
            )
            advanceUntilIdle()
            assertTrue(true)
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
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration()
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
                FakeFeatureToggleService(),
                AppLockManager(),
                fakePerformanceMonitor(),
                FakeBuildConfiguration(),
                deepLinkInbox = inbox
            )
            advanceUntilIdle()

            assertEquals(com.kmp.base.core.navigation.DeepLinkRoute.Market, viewModel.pendingDeepLink.value)
            kotlin.test.assertNull(inbox.pending.value, "the inbox must be emptied once delivered")
        }
}
