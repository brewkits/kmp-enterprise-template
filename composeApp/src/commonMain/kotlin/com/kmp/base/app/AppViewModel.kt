package com.kmp.base.app

import com.kmp.base.core.common.util.SessionManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.base.core.common.auth.AppLockManager
import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.auth.BiometricResult
import com.kmp.base.core.navigation.DeepLinkRoute
import com.kmp.base.core.common.security.AttestationResult
import com.kmp.base.core.common.security.DeviceAttestor
import com.kmp.base.core.common.security.SecurityChecker
import com.kmp.base.core.common.security.SecurityThreat
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.feature.FeatureToggleService
import com.kmp.base.feature.settings.data.model.AppLanguage
import com.kmp.base.feature.settings.data.model.AppTheme
import com.kmp.base.feature.settings.data.repository.SettingRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

import com.kmp.base.core.common.update.InAppUpdateManager
import com.kmp.base.core.common.update.UpdateAvailability

@Suppress("LongParameterList")
class AppViewModel(
    private val databaseManager: com.kmp.base.core.database.DatabaseManager,
    private val biometricAuthManager: BiometricAuthManager,
    private val settingRepository: SettingRepository,
    private val securityChecker: SecurityChecker,
    private val deviceAttestor: DeviceAttestor,
    private val attestationGateway: com.kmp.base.security.AttestationGateway,
    private val featureToggleService: FeatureToggleService,
    private val appLockManager: AppLockManager,
    private val performanceMonitor: com.kmp.base.core.telemetry.PerformanceMonitor,
    private val buildConfiguration: com.kmp.base.core.logger.BuildConfiguration,
    private val inAppUpdateManager: InAppUpdateManager? = null,
    private val deepLinkInbox: DeepLinkInbox = DeepLinkInbox(),
    private val sessionManager: SessionManager? = null,
) : ViewModel() {
    /** Debug-only destinations (e.g. the feature-flag screen) must not be reachable by links in release. */
    val allowDebugRoutes: Boolean get() = buildConfiguration.isDebug

    private val _isInitializing = MutableStateFlow(true)
    val isInitializing: StateFlow<Boolean> = _isInitializing.asStateFlow()

    private val _isLocked = MutableStateFlow(appLockManager.isLocked.value)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _isBiometricAvailable = MutableStateFlow(false)
    val isBiometricAvailable: StateFlow<Boolean> = _isBiometricAvailable.asStateFlow()

    private val _appTheme = MutableStateFlow(AppTheme.LIGHT)
    val appTheme: StateFlow<AppTheme> = _appTheme.asStateFlow()

    private val _appLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _pendingDeepLink = MutableStateFlow<DeepLinkRoute?>(null)
    val pendingDeepLink: StateFlow<DeepLinkRoute?> = _pendingDeepLink.asStateFlow()

    private val _securityThreats = MutableSharedFlow<List<SecurityThreat>>(replay = 1, extraBufferCapacity = 1)
    val securityThreats: SharedFlow<List<SecurityThreat>> = _securityThreats.asSharedFlow()

    private val _updateAvailability = MutableStateFlow<UpdateAvailability>(UpdateAvailability.UpToDate)
    val updateAvailability: StateFlow<UpdateAvailability> = _updateAvailability.asStateFlow()

    companion object {
        private const val DB_INIT_TIMEOUT_MS = 10_000L
    }

    init {
        // Debug only: it keeps a frame callback running every vsync and logs each slow frame.
        if (buildConfiguration.isDebug) performanceMonitor.start()

        viewModelScope.launch {
            try {
                val db = withTimeoutOrNull(DB_INIT_TIMEOUT_MS) { databaseManager.getDatabase() }
                if (db == null) {
                    AppLogger.e("AppViewModel", "Database init timed out after 10s")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception
            ) {
                AppLogger.e("AppViewModel", "Database init failed: ${e.message}", e)
            } finally {
                _isInitializing.value = false
            }
        }

        viewModelScope.launch {
            runSecurityChecks()
        }

        viewModelScope.launch {
            featureToggleService.loadOverrides()
        }

        viewModelScope.launch {
            deepLinkInbox.pending.collect { uri ->
                if (uri != null) {
                    handleDeepLink(uri)
                    deepLinkInbox.consume(uri)
                }
            }
        }

        viewModelScope.launch {
            checkAppUpdates()
        }

        // A process restored with a saved session starts locked: the background timer of
        // AppLockManager does not survive process death. Devices with no way to authenticate are
        // not locked, otherwise they would be signed out on every launch.
        viewModelScope.launch {
            if (sessionManager?.isLoggedIn == true && biometricAuthManager.isAvailable()) {
                appLockManager.lock()
            }
        }

        appLockManager.isLocked
            .onEach { _isLocked.value = it }
            .launchIn(viewModelScope)

        viewModelScope.launch {
            _isBiometricAvailable.value = biometricAuthManager.isAvailable()
        }

        settingRepository.appTheme
            .onEach { _appTheme.value = it }
            .launchIn(viewModelScope)

        settingRepository.appLanguage
            .onEach { _appLanguage.value = it }
            .launchIn(viewModelScope)
    }

    private suspend fun checkAppUpdates() {
        // 1. Check Force Update via Firebase Remote Config. Fetch first: reading straight away
        // applied a raised minimum only on the launch after the one that downloaded it.
        featureToggleService.refresh()
        val minRequiredVersion = featureToggleService.getLong(com.kmp.base.core.feature.Feature.MIN_APP_VERSION)
        val currentVersion = buildConfiguration.buildNumber.toLongOrNull() ?: 0L

        if (minRequiredVersion > 0 && currentVersion < minRequiredVersion) {
            val availability = UpdateAvailability.ImmediateUpdateRequired(
                versionCode = minRequiredVersion.toInt(),
                versionName = "Critical Security Patch"
            )
            _updateAvailability.value = availability
            inAppUpdateManager?.startUpdate()
            return
        }

        // 2. Check standard updates via InAppUpdateManager (Play Store/App Store)
        inAppUpdateManager?.let { manager ->
            val availability = manager.checkForUpdate()
            _updateAvailability.value = availability
            if (availability is UpdateAvailability.ImmediateUpdateRequired) {
                manager.startUpdate()
            }
        }
    }

    private suspend fun runSecurityChecks() {
        val threats = securityChecker.detectThreats()
        if (threats.isNotEmpty()) {
            AppLogger.w("AppViewModel", "Security threats detected: $threats")
            _securityThreats.emit(threats)
        }

        attestDevice(deviceAttestor, attestationGateway)
    }

    fun onAppBackground() {
        appLockManager.onBackground()
    }

    fun onAppForeground() {
        appLockManager.onForeground()
        // There is nothing to protect while signed out.
        if (sessionManager?.isLoggedIn == false) appLockManager.unlock()

        viewModelScope.launch {
            val canAuthenticate = biometricAuthManager.isAvailable()
            _isBiometricAvailable.value = canAuthenticate
            // Same rule as at launch: a device that cannot authenticate anyone is not locked.
            if (!canAuthenticate) appLockManager.unlock()
        }

        viewModelScope.launch {
            featureToggleService.refresh()
        }

        viewModelScope.launch {
            checkAppUpdates()
        }
    }

    fun unlockApp(
        title: String = "Unlock App",
        subtitle: String = "Confirm your identity to continue"
    ) {
        viewModelScope.launch {
            when (biometricAuthManager.authenticate(title = title, subtitle = subtitle)) {
                BiometricResult.Success -> {
                    appLockManager.unlock()
                }

                // The device can no longer verify anyone (screen lock removed). Staying locked
                // would strand the user and unlocking would bypass the lock, so sign out.
                BiometricResult.NotAvailable -> {
                    sessionManager?.logout()
                    appLockManager.unlock()
                }

                else -> {
                    Unit
                }
            }
        }
    }

    /** Ends the session and wipes local data. Safe to call repeatedly. */
    fun endSession() {
        viewModelScope.launch {
            sessionManager?.logout()
            appLockManager.unlock()
        }
    }

    fun queueDeepLink(route: DeepLinkRoute) {
        _pendingDeepLink.value = route
    }

    fun handleDeepLink(uri: String) {
        val route = com.kmp.base.core.navigation.DeepLinkRouter
            .parse(uri)
        if (route != null) {
            queueDeepLink(route)
        }
    }

    fun consumeDeepLink() {
        _pendingDeepLink.value = null
    }

    override fun onCleared() {
        super.onCleared()
        performanceMonitor.stop()
    }
}

private suspend fun attestDevice(
    attestor: DeviceAttestor,
    gateway: com.kmp.base.security.AttestationGateway
) {
    // Without a server challenge there is nothing to prove and nobody to check the answer.
    val nonce = gateway.challenge() ?: return
    when (val result = attestor.requestAttestation(nonce)) {
        is AttestationResult.Success -> {
            if (!gateway.verify(nonce, result.token, result.keyId)) {
                AppLogger.w("AppViewModel", "The server did not accept the device attestation")
            }
        }

        is AttestationResult.Failure -> {
            AppLogger.w("AppViewModel", "Device attestation failed: ${result.reason}")
        }

        AttestationResult.Unavailable -> {
            AppLogger.d("AppViewModel", "Device attestation not available on this build/device")
        }
    }
}
