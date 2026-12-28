package com.kmp.base.app

import kotlinx.coroutines.flow.drop
import com.kmp.base.core.common.mvi.GlobalMviEvent
import com.kmp.base.core.common.mvi.GlobalMviEvents
import com.kmp.base.core.common.sync.PendingUserWork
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withTimeoutOrNull

import com.kmp.base.core.common.update.InAppUpdateManager
import com.kmp.base.core.common.update.UpdateAvailability

// TooManyFunctions: the app-wide coordinator (lock, session, links, updates); each function is
// a separate lifecycle entry point the UI calls, so splitting the class would only move them.
@Suppress("LongParameterList", "TooManyFunctions")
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
    private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO,
    /**
     * Fires when the backend's config changed, for backends that push such signals (Firebase's
     * real-time updates; the demo server). Each change fetches the config again and re-checks
     * the minimum app version at once, instead of at the next foreground.
     */
    private val configChanges: kotlinx.coroutines.flow.Flow<Any?>? = null,
    private val pendingWork: PendingUserWork? = null,
) : ViewModel() {
    /** Debug-only destinations (e.g. the feature-flag screen) must not be reachable by links in release. */
    val allowDebugRoutes: Boolean get() = buildConfiguration.isDebug

    private val _isInitializing = MutableStateFlow(true)
    val isInitializing: StateFlow<Boolean> = _isInitializing.asStateFlow()

    /** Whether a session existed at launch; read off the main thread before [isInitializing] ends. */
    private val _startsSignedIn = MutableStateFlow(false)
    val startsSignedIn: StateFlow<Boolean> = _startsSignedIn.asStateFlow()

    val isLocked: StateFlow<Boolean> = appLockManager.isLocked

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

        configChanges
            // The first value is the state at launch, already covered by the launch check.
            ?.drop(1)
            // Its own check, not launchUpdateCheck(): a launch check still in flight would absorb
            // it and fetch the config from before the change.
            ?.onEach { viewModelScope.launch { checkAppUpdates() } }
            ?.launchIn(viewModelScope)

        viewModelScope.launch {
            try {
                // SessionManager.isLoggedIn reads the Keystore/Keychain synchronously the first
                // time and caches the answer. Read it here, off the main thread and before the
                // splash ends, so the start destination and every later main-thread read hit
                // the cache instead of blocking the UI on secure storage.
                _startsSignedIn.value =
                    kotlinx.coroutines.withContext(ioDispatcher) {
                        // userId too: after process death it is read back from secure storage,
                        // and HomeViewModel reads it on the main thread.
                        sessionManager?.userId
                        sessionManager?.isLoggedIn == true
                    }
                // A process restored with a saved session starts locked: the background timer of
                // AppLockManager does not survive process death. Here, before the splash ends, so
                // that no screen is ever drawn first. Devices with no way to authenticate are
                // not locked, otherwise they would be signed out on every launch.
                if (_startsSignedIn.value && biometricAuthManager.isAvailable()) appLockManager.lock()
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

        launchUpdateCheck()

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
                versionCode = minRequiredVersion.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                // Not user-facing copy: the dialog shows its own localised text. The required
                // build number is the only fact known here.
                versionName = minRequiredVersion.toString()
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
        // File-system and PackageManager probes: blocking I/O, so not on the main thread.
        val threats = kotlinx.coroutines.withContext(ioDispatcher) { securityChecker.detectThreats() }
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

        // checkAppUpdates() refreshes the feature toggles itself; a separate refresh here (and
        // one in App's LaunchedEffect) fetched Remote Config three times per foreground.
        launchUpdateCheck()
    }

    private var updateCheckJob: kotlinx.coroutines.Job? = null

    /**
     * Init and the first ON_START both ask for a check at launch. Running both would race two
     * fetches and could call startUpdate() twice, so a check already in flight absorbs the second
     * request.
     */
    private fun launchUpdateCheck() {
        if (updateCheckJob?.isActive == true) return
        updateCheckJob = viewModelScope.launch { checkAppUpdates() }
    }

    /** [title] and [subtitle] are supplied by the lock screen, already localised. */
    fun unlockApp(
        title: String,
        subtitle: String
    ) {
        viewModelScope.launch {
            // Hardware-bound: success means secure hardware released the enrolled secret, not just
            // that a prompt reported success (see BiometricAuthManager.unlockWithDeviceKey).
            when (biometricAuthManager.unlockWithDeviceKey(title = title, subtitle = subtitle)) {
                BiometricResult.Success -> {
                    appLockManager.unlock()
                }

                // The device can no longer verify anyone (screen lock removed). Staying locked
                // would strand the user and unlocking would bypass the lock, so sign out.
                BiometricResult.NotAvailable -> {
                    signOutUnasked()
                }

                // A biometric was added or removed since the key was created: whoever is holding
                // the phone may have enrolled their own. Require a full sign-in.
                BiometricResult.KeyInvalidated -> {
                    AppLogger.w("AppViewModel", "Biometrics changed since the app-lock key was made; signing out")
                    signOutUnasked()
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
            signOutUnasked()
        }
    }

    /**
     * A sign-out the user did not ask for (Settings asks first, and has emptied the outbox by the
     * time this runs). Transfers still waiting are lost with the session, so the user is told.
     */
    private suspend fun signOutUnasked() {
        val lost = pendingTransfers()
        sessionManager?.logout()
        appLockManager.unlock()
        if (lost > 0) GlobalMviEvents.emit(GlobalMviEvent.ShowSystemMessage("error_pending_transfers_lost"))
    }

    private suspend fun pendingTransfers(): Int =
        try {
            pendingWork?.count() ?: 0
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            // The database may be the very thing that broke: signing out must still happen.
            AppLogger.w("AppViewModel", "Could not count the transfers waiting to be sent", e)
            0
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
