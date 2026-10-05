package com.kmp.base.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.kmp.base.core.feature.FeatureToggleService
import com.kmp.base.core.navigation.DeepLinkRouter
import com.kmp.base.core.navigation.DeepLinkRoute
import com.kmp.base.core.navigation.NavRoute
import com.kmp.base.core.navigation.Navigator
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.feature.login.api.LoginFeatureApi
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
) {
    val navController = rememberNavController()
    val navigator: Navigator = koinInject()
    val appTheme by viewModel.appTheme.collectAsState()
    val appLanguage by viewModel.appLanguage.collectAsState()
    val isLocked by viewModel.isLocked.collectAsState()
    val isBiometricAvailable by viewModel.isBiometricAvailable.collectAsState()
    val pendingDeepLink by viewModel.pendingDeepLink.collectAsState()
    val isInitializing by viewModel.isInitializing.collectAsState()

    AppLifecycleHandler(viewModel)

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

    LaunchedEffect(pendingDeepLink) {
        val route = pendingDeepLink ?: return@LaunchedEffect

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

    GlobalEventsHandler(navigator, { globalError = it })

    NavigationEventHandler(navController = navController)

    key(appLanguage.code) {
        CompositionLocalProvider(LocalAppLocale provides appLanguage.code) {
            AppTheme(darkTheme = appTheme == SettingsAppTheme.DARK, languageCode = appLanguage.code) {
                if (isInitializing) {
                    SplashScreen()
                } else {
                    val contentState = AppContentState(
                        navController = navController,
                        globalError = globalError,
                        isLocked = isLocked,
                        isBiometricAvailable = isBiometricAvailable,
                        onDismissError = { globalError = null },
                        onUnlock = { viewModel.unlockApp() },
                        loginFeature = loginFeature,
                        synergyDemoFeature = synergyDemoFeature,
                        navigator = navigator
                    )
                    AppContent(contentState)
                }
            }
        }
    }
}

@Composable
private fun AppLifecycleHandler(viewModel: AppViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val featureToggleService: FeatureToggleService = koinInject()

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

    LaunchedEffect(Unit) {
        featureToggleService.refresh()
    }
}

@Composable
private fun GlobalEventsHandler(
    navigator: Navigator,
    onErrorEmit: (ApiError) -> Unit
) {
    val globalErrorManager: com.kmp.base.core.common.error.GlobalErrorManager = koinInject()

    LaunchedEffect(Unit) {
        GlobalMviEvents.events.collect { event ->
            when (event) {
                is GlobalMviEvent.Logout -> {
                    navigator.navigateTo(NavRoute.Login)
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
    val isBiometricAvailable: Boolean,
    val onDismissError: () -> Unit,
    val onUnlock: () -> Unit,
    val loginFeature: LoginFeatureApi,
    val synergyDemoFeature: SynergyDemoFeatureApi,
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
                state.navigator.navigateTo(NavRoute.Login)
            }
        )

        NavHost(
            navController = state.navController,
            startDestination = NavRoute.Login,
            modifier = Modifier.fillMaxSize()
        ) {
            composable<NavRoute.Login> { state.loginFeature.LoginScreen() }
            composable<NavRoute.Home> { backStackEntry ->
                val homeRoute = backStackEntry.toRoute<NavRoute.Home>()
                HomePage(initialTabName = homeRoute.tab)
            }
            composable<NavRoute.DebugFeatures> {
                DebugFeatureDashboard(onBack = { state.navController.popBackStack() })
            }
            composable<NavRoute.SynergyDemo> {
                state.synergyDemoFeature.SynergyScreen()
            }
        }

        if (state.isLocked) {
            LockOverlay(state.isBiometricAvailable, state.onUnlock)
        }
    }
}

@Composable
private fun LockOverlay(
    isBiometricAvailable: Boolean,
    onUnlock: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        Button(onClick = onUnlock) {
            Text(if (isBiometricAvailable) "Unlock with Biometrics" else "Unlock App")
        }
    }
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
