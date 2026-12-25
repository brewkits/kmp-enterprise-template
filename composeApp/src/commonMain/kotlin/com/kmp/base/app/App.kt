package com.kmp.base.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalUriHandler
import com.kmp.base.core.common.update.UpdateAvailability
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.common.security.SecurityThreat
import com.kmp.base.core.ui.action_ok
import com.kmp.base.core.ui.msg_device_compromised
import com.kmp.base.platform.NotificationPermissionEffect
import com.kmp.base.push.PushRegistrar
import com.kmp.base.core.ui.action_open_app
import com.kmp.base.core.ui.msg_update_required
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.compose.currentBackStackEntryAsState
import com.kmp.base.core.common.mvi.UiAction
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.component.AppSnackbarHost
import com.kmp.base.core.ui.component.rememberAppSnackbarState
import com.kmp.base.core.ui.i18n.resolveMessage
import com.kmp.base.core.ui.lock_prompt_subtitle
import com.kmp.base.core.ui.lock_prompt_title
import com.kmp.base.core.ui.lock_unlock
import com.kmp.base.core.ui.lock_sign_out
import com.kmp.base.core.ui.mvi.LocalUiActionHandler
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.kmp.base.core.ui.components.XRayFrame
import com.kmp.base.core.ui.theme.Brands
import com.kmp.base.feature.wallet.api.WalletActivityRoute
import com.kmp.base.feature.wallet.api.WalletFeatureApi
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.kmp.base.core.common.mvi.GlobalMviEvent
import com.kmp.base.core.common.mvi.GlobalMviEvents
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity
import com.kmp.base.core.navigation.DeepLinkRouter
import com.kmp.base.core.navigation.DeepLinkRoute
import com.kmp.base.core.navigation.NavRoute
import com.kmp.base.core.navigation.Navigator
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.feature.login.api.LoginFeatureApi
import com.kmp.base.feature.showcase.api.ShowcaseFeatureApi
import com.kmp.base.feature.synergydemo.api.SynergyDemoFeatureApi
import com.kmp.base.feature.settings.data.model.AppTheme as SettingsAppTheme
import com.kmp.base.navigation.NavigationEventHandler
import com.kmp.base.platform.LocalAppLocale
import com.kmp.base.ui.common.GlobalErrorHandler
import com.kmp.base.debug.DebugFeatureDashboard
import com.kmp.base.ui.home.HomePage
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun App(
    viewModel: AppViewModel = koinViewModel(),
    loginFeature: LoginFeatureApi = koinInject(),
    synergyDemoFeature: SynergyDemoFeatureApi = koinInject(),
    showcaseFeature: ShowcaseFeatureApi = koinInject(),
) {
    val navController = rememberNavController()
    val navigator: Navigator = koinInject()
    val appTheme by viewModel.appTheme.collectAsState()
    val appLanguage by viewModel.appLanguage.collectAsState()
    val isLocked by viewModel.isLocked.collectAsState()
    val pendingDeepLink by viewModel.pendingDeepLink.collectAsState()
    val isInitializing by viewModel.isInitializing.collectAsState()
    // Demo and dev builds can preview other white-label brands from the showcase panel.
    val brand = Brands.byId(showcaseFeature.selectedBrandId())

    AppLifecycleHandler(viewModel)

    val sessionManager: SessionManager = koinInject()
    // Only decides where a fresh NavHost starts, and the NavHost exists only once initialising
    // has finished. AppViewModel reads the session off the main thread before the splash ends;
    // reading SessionManager.isLoggedIn here did a synchronous Keystore/Keychain read on the UI
    // thread during the first frame.
    val startsSignedIn by viewModel.startsSignedIn.collectAsState()
    val startDestination: NavRoute =
        remember(isInitializing) { if (startsSignedIn) NavRoute.Home() else NavRoute.Login }
    val currentEntry by navController.currentBackStackEntryAsState()
    val updateAvailability by viewModel.updateAvailability.collectAsState()
    val environment: Environment = koinInject()

    LaunchedEffect(Unit) {
        // Configure SDUI button click action routing
        com.kmp.base.core.ui.sdui.SduiComponentRegistry.onButtonClick = { url ->
            try {
                val parsed = com.kmp.base.core.navigation.DeepLinkRouter
                    .parse(url)
                if (parsed != null) {
                    val route = com.kmp.base.core.navigation.DeepLinkRouter
                        .toNavRoute(parsed, allowDebugRoutes = viewModel.allowDebugRoutes)
                    if (route != null) {
                        navigator.navigateTo(route)
                    }
                }
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception
            ) {
                com.kmp.base.core.logger.AppLogger
                    .e("SDUI", "Failed to route SDUI button click: $url", e)
            }
        }
    }

    var globalError by remember { mutableStateOf<ApiError?>(null) }

    // Re-evaluated on navigation, which is when a sign-in or sign-out becomes visible here.
    PushSetup(hasDestination = currentEntry != null, sessionManager = sessionManager)

    // Keyed on the current destination too: a link received while signed out stays pending and
    // is retried once the user has signed in and navigation has moved on.
    LaunchedEffect(pendingDeepLink, currentEntry?.destination?.route) {
        val route = pendingDeepLink ?: return@LaunchedEffect
        if (currentEntry == null || !sessionManager.isLoggedIn) return@LaunchedEffect

        try {
            // Mini-app links resolve to Home(tab = "miniapp:<id>") and HomePage launches the app.
            // Launching here as well started it twice (onCreate ran twice).
            val navRoute = DeepLinkRouter.toNavRoute(route, allowDebugRoutes = viewModel.allowDebugRoutes)
            if (navRoute != null) navigator.navigateTo(navRoute)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            com.kmp.base.core.logger.AppLogger
                .e("DEEP_LINK", "Could not open deep link route ${route::class.simpleName}", e)
        } finally {
            // Always consume, or the same failing link is replayed on every recomposition.
            viewModel.consumeDeepLink()
        }
    }

    GlobalEventsHandler(navigator, viewModel, { globalError = it })

    NavigationEventHandler(navController = navController)

    key(appLanguage.code) {
        CompositionLocalProvider(LocalAppLocale provides appLanguage.code) {
            AppTheme(darkTheme = appTheme == SettingsAppTheme.DARK, languageCode = appLanguage.code, brand = brand) {
                val snackbarState = rememberAppSnackbarState()
                val uiActionHandler = rememberUiActionHandler(navigator, snackbarState) { globalError = it }
                if (isInitializing) {
                    SplashScreen()
                } else {
                    val contentState = AppContentState(
                        navController = navController,
                        globalError = globalError,
                        isLocked = isLocked,
                        onDismissError = { globalError = null },
                        startDestination = startDestination,
                        snackbarState = snackbarState,
                        onUnlock = { title, subtitle -> viewModel.unlockApp(title, subtitle) },
                        onEndSession = { viewModel.endSession() },
                        onDeepLink = { viewModel.handleDeepLink(it) },
                        loginFeature = loginFeature,
                        synergyDemoFeature = synergyDemoFeature,
                        showcaseFeature = showcaseFeature,
                        navigator = navigator
                    )
                    CompositionLocalProvider(LocalUiActionHandler provides uiActionHandler) {
                        AppContent(contentState)
                    }
                    SecurityWarningDialog(viewModel, environment)
                    if (updateAvailability is UpdateAvailability.ImmediateUpdateRequired) {
                        ForceUpdateDialog(
                            storeUrl = if (environment.isAndroid) environment.playStoreUrl else environment.appStoreUrl
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLifecycleHandler(viewModel: AppViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackground()
                }

                Lifecycle.Event.ON_START -> {
                    viewModel.onAppForeground()
                }

                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun GlobalEventsHandler(
    navigator: Navigator,
    viewModel: AppViewModel,
    onErrorEmit: (ApiError) -> Unit
) {
    val globalErrorManager: com.kmp.base.core.common.error.GlobalErrorManager = koinInject()

    LaunchedEffect(Unit) {
        GlobalMviEvents.events.collect { event ->
            when (event) {
                // Also raised by the network layer when the refresh token is rejected, in which
                // case nothing has been wiped yet.
                is GlobalMviEvent.Logout -> {
                    viewModel.endSession()
                    navigator.navigateAndClear(NavRoute.Login)
                }

                is GlobalMviEvent.ShowSystemMessage -> {
                    onErrorEmit(
                        ApiError(
                            messageKey = event.message,
                            severity = ErrorSeverity.MEDIUM,
                            action = ErrorAction.NONE
                        )
                    )
                }

                else -> {}
            }
        }
    }

    LaunchedEffect(Unit) {
        globalErrorManager.errors.collect { error ->
            onErrorEmit(error)
        }
    }
}

private data class AppContentState(
    val navController: androidx.navigation.NavHostController,
    val globalError: ApiError?,
    val isLocked: Boolean,
    val onDismissError: () -> Unit,
    val startDestination: NavRoute,
    val snackbarState: SnackbarHostState,
    val onUnlock: (title: String, subtitle: String) -> Unit,
    val onEndSession: () -> Unit,
    val onDeepLink: (String) -> Unit,
    val loginFeature: LoginFeatureApi,
    val synergyDemoFeature: SynergyDemoFeatureApi,
    val showcaseFeature: ShowcaseFeatureApi,
    val navigator: Navigator
)

@Composable
private fun AppContent(state: AppContentState) {
    Box(Modifier.fillMaxSize()) {
        GlobalErrorHandler(
            error = state.globalError,
            onDismiss = state.onDismissError,
            onLogout = {
                state.onDismissError()
                state.onEndSession()
            },
            onDeepLink = state.onDeepLink
        )

        // X-ray labels (DEMO / DEV builds, when switched on) name the module behind each screen.
        state.showcaseFeature.XRayScope {
            NavHost(
                navController = state.navController,
                startDestination = state.startDestination,
                modifier = Modifier.fillMaxSize()
            ) {
                composable<NavRoute.Login> { XRayFrame(":feature:login:impl") { state.loginFeature.LoginScreen() } }
                composable<NavRoute.Home> { backStackEntry ->
                    val homeRoute = backStackEntry.toRoute<NavRoute.Home>()
                    HomePage(initialTabName = homeRoute.tab)
                }
                composable<WalletActivityRoute> {
                    XRayFrame(":feature:wallet:impl") { koinInject<WalletFeatureApi>().ActivityScreen() }
                }
                composable<NavRoute.DebugFeatures> {
                    XRayFrame(":composeApp") { DebugFeatureDashboard(onBack = { state.navController.popBackStack() }) }
                }
                composable<NavRoute.SynergyDemo> {
                    XRayFrame(":feature:synergy-demo:impl") { state.synergyDemoFeature.SynergyScreen() }
                }
            }
        }

        AppSnackbarHost(state.snackbarState, Modifier.align(Alignment.BottomCenter))

        // Chaos panel and network inspector (DEMO / DEV builds only; draws nothing otherwise).
        state.showcaseFeature.ShowcaseOverlay()

        if (state.isLocked) {
            LockOverlay(onUnlock = state.onUnlock, onSignOut = state.onEndSession)
        }
    }
}

@Composable
private fun rememberUiActionHandler(
    navigator: Navigator,
    snackbarState: SnackbarHostState,
    onError: (ApiError) -> Unit
): (UiAction) -> Unit {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val currentOnError by rememberUpdatedState(onError)
    return remember(navigator, snackbarState, focusManager, keyboard) {
        { action ->
            when (action) {
                is UiAction.ShowError -> {
                    currentOnError(action.error)
                }

                is UiAction.ShowToast -> {
                    scope.launch { snackbarState.showSnackbar(resolveMessage(action.message)) }
                    Unit
                }

                is UiAction.Navigate -> {
                    navigator.navigateTo(action.route)
                }

                UiAction.NavigateBack -> {
                    navigator.back()
                }

                UiAction.HideKeyboard -> {
                    keyboard?.hide() ?: Unit
                }

                UiAction.ClearFocus -> {
                    focusManager.clearFocus()
                }

                // Screens render their own progress indicators from state.
                is UiAction.ShowLoading -> {
                    Unit
                }
            }
        }
    }
}

@Composable
private fun LockOverlay(
    onUnlock: (title: String, subtitle: String) -> Unit,
    onSignOut: () -> Unit
) {
    val title = stringResource(Res.string.lock_prompt_title)
    val subtitle = stringResource(Res.string.lock_prompt_subtitle)

    // A dialog is its own window: unlike a Box drawn on top, it cannot be touched through and the
    // back gesture does not reach the screens underneath.
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Button(onClick = { onUnlock(title, subtitle) }) {
                    Text(stringResource(Res.string.lock_unlock))
                }
                // The unlock key needs the enrolled biometric. After too many failed attempts
                // the sensor locks out; without this the only way past the lock screen was to
                // clear the app's data.
                TextButton(onClick = onSignOut) {
                    Text(stringResource(Res.string.lock_sign_out))
                }
            }
        }
    }
}

/** Registers this device for push notifications once someone is signed in. */
@Composable
private fun PushSetup(
    hasDestination: Boolean,
    sessionManager: SessionManager
) {
    val pushRegistrar: PushRegistrar = koinInject()
    if (hasDestination && sessionManager.isLoggedIn) {
        NotificationPermissionEffect(onResult = { pushRegistrar.register() })
    }
}

/**
 * Warns, without blocking, when the device looks rooted or jailbroken. Release backends only:
 * emulators and developer machines trip these heuristics all the time.
 */
@Composable
private fun SecurityWarningDialog(
    viewModel: AppViewModel,
    environment: Environment
) {
    var compromised by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        val enforced = environment.flavor == AppFlavor.PRODUCTION || environment.flavor == AppFlavor.STAGING
        viewModel.securityThreats.collect { threats ->
            compromised = enforced && threats.any { it != SecurityThreat.DEBUGGER_ATTACHED }
        }
    }
    if (compromised) {
        AlertDialog(
            onDismissRequest = { compromised = false },
            text = { Text(stringResource(Res.string.msg_device_compromised)) },
            confirmButton = {
                TextButton(onClick = { compromised = false }) { Text(stringResource(Res.string.action_ok)) }
            }
        )
    }
}

/** Blocks the app: it cannot be dismissed, only followed to the store. */
@Composable
private fun ForceUpdateDialog(storeUrl: String) {
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        text = { Text(stringResource(Res.string.msg_update_required)) },
        confirmButton = {
            TextButton(onClick = {
                runCatching { uriHandler.openUri(storeUrl) }
                    .onFailure { AppLogger.e("ForceUpdate", "Cannot open $storeUrl", it) }
            }) {
                Text(stringResource(Res.string.action_open_app))
            }
        }
    )
}

@Composable
private fun SplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(AppTheme.colors.backgroundPrimary),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = AppTheme.colors.primary)
    }
}
