package com.kmp.base.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import com.kmp.base.ui.privacy.ConsentPrompt
import com.kmp.base.core.common.auth.AppLockManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import com.kmp.base.core.ui.action_back
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.Environment
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.stress_lab_open
import com.kmp.base.core.ui.bottom_item_market
import com.kmp.base.core.ui.bottom_item_portfolio
import com.kmp.base.core.ui.bottom_item_setting
import com.kmp.base.core.ui.bottom_item_wallet
import com.kmp.base.core.ui.bottom_item_apps
import com.kmp.base.feature.store.api.StoreFeatureApi
import com.kmp.base.feature.wallet.api.WalletFeatureApi
import com.kmp.base.core.ui.components.FeatureErrorBoundary
import com.kmp.base.core.ui.model.HomeTab
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.feature.market.api.MarketFeatureApi
import com.kmp.base.feature.portfolio.api.PortfolioFeatureApi
import com.kmp.base.feature.settings.api.SettingsFeatureApi
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

import com.kmp.base.core.miniapp.runtime.ui.MiniAppContainer
import com.kmp.base.core.miniapp.runtime.MiniAppManager
import com.kmp.base.core.navigation.DeepLinkRouter

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList")
@Composable
fun HomePage(
    viewModel: HomeViewModel = koinViewModel(),
    marketFeature: MarketFeatureApi = koinInject(),
    portfolioFeature: PortfolioFeatureApi = koinInject(),
    settingsFeature: SettingsFeatureApi = koinInject(),
    miniAppManager: MiniAppManager = koinInject(),
    environment: Environment = koinInject(),
    initialTabName: String? = null
) {
    LaunchedEffect(initialTabName) {
        viewModel.initFromSession()
        when {
            initialTabName == null -> {
                Unit
            }

            initialTabName.startsWith(DeepLinkRouter.MINI_APP_TAB_PREFIX) -> {
                // Reached from deep links, i.e. from outside the app: an unsigned or invalid
                // mini-app throws MiniAppSecurityException, which must not crash the app.
                // launchApp has already reported the failure to the user.
                try {
                    miniAppManager.launchApp(initialTabName.removePrefix(DeepLinkRouter.MINI_APP_TAB_PREFIX))
                } catch (e: com.kmp.base.core.miniapp.api.MiniAppSecurityException) {
                    com.kmp.base.core.logger.AppLogger
                        .w("HomePage", "Mini-app launch refused: ${e.message}")
                }
            }

            else -> {
                viewModel.selectTabByName(initialTabName)
            }
        }
    }

    val state by viewModel.state.collectAsState()
    val activeMiniApp by miniAppManager.activeApp.collectAsState()
    // First-run privacy question; draws nothing once answered.
    // Not while locked: it would open on top of the lock screen.
    val locked by koinInject<AppLockManager>().isLocked.collectAsState()
    if (!locked) ConsentPrompt(koinInject())

    val showcaseEnabled = environment.flavor == AppFlavor.DEMO || environment.flavor == AppFlavor.DEV
    run {
        Scaffold(
            topBar = {
                if (activeMiniApp == null) {
                    if (showcaseEnabled) ShowcaseTopBar()
                } else {
                    // Mini-App Top Bar with back button to close
                    MiniAppTopBar(
                        title = activeMiniApp?.manifest?.name ?: "Mini-App",
                        onClose = { miniAppManager.closeCurrentApp() }
                    )
                }
            },
            bottomBar = {
                if (activeMiniApp == null) {
                    HomeBottomBar(
                        selectedTab = state.selectedTab,
                        onTabSelected = { viewModel.selectTab(it) }
                    )
                }
            }
        ) { paddingValues ->
            Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
                if (activeMiniApp != null) {
                    MiniAppContainer(miniAppManager)
                } else {
                    HomeFeatureContent(
                        selectedTab = state.selectedTab,
                        marketFeature = marketFeature,
                        portfolioFeature = portfolioFeature,
                        settingsFeature = settingsFeature
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MiniAppTopBar(
    title: String,
    onClose: () -> Unit
) {
    val colors = AppTheme.colors
    TopAppBar(
        title = { Text(title, style = AppTheme.typography.h3) },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.ArrowBack, contentDescription = stringResource(Res.string.action_back))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.backgroundPrimary,
            titleContentColor = colors.textPrimary,
            navigationIconContentColor = colors.primary
        )
    )
}

@Composable
private fun HomeFeatureContent(
    selectedTab: HomeTab,
    marketFeature: MarketFeatureApi,
    portfolioFeature: PortfolioFeatureApi,
    settingsFeature: SettingsFeatureApi
) {
    // A short crossfade between tabs.
    Crossfade(targetState = selectedTab, label = "home-tab") { tab ->
        when (tab) {
            HomeTab.WALLET -> {
                FeatureErrorBoundary("Wallet", onReset = {}, module = ":feature:wallet:impl") {
                    koinInject<WalletFeatureApi>().WalletScreen()
                }
            }

            HomeTab.MARKET -> {
                FeatureErrorBoundary("Market", onReset = {}, module = ":feature:market:impl") {
                    marketFeature.MarketScreen()
                }
            }

            HomeTab.PORTFOLIO -> {
                FeatureErrorBoundary("Portfolio", onReset = {}, module = ":feature:portfolio:impl") {
                    portfolioFeature.PortfolioScreen()
                }
            }

            HomeTab.APPS -> {
                FeatureErrorBoundary("Apps", onReset = {}, module = ":feature:store:impl") {
                    koinInject<StoreFeatureApi>().StoreScreen()
                }
            }

            HomeTab.SETTINGS -> {
                FeatureErrorBoundary("Settings", onReset = {}, module = ":feature:settings:impl") {
                    settingsFeature.SettingsScreen()
                }
            }
        }
    }
}

/**
 * Demo and dev builds only: the way into the stress lab. Production builds have no top bar.
 * (A "KMP Compose / Native UI" switch lived here; its native side was a placeholder card, so
 * it was removed rather than shown off.)
 */
@Composable
private fun ShowcaseTopBar(navigator: com.kmp.base.core.navigation.Navigator = koinInject()) {
    Surface(
        color = AppTheme.colors.backgroundPrimary.copy(alpha = 0.9f),
        modifier = Modifier.statusBarsPadding(),
    ) {
        Row(
            // Start: the chaos-panel bubble sits at the top end of every screen.
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Start,
        ) {
            TextButton(onClick = { navigator.navigateTo(com.kmp.base.core.navigation.NavRoute.SynergyDemo) }) {
                Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(Res.string.stress_lab_open))
            }
        }
    }
}

@Composable
private fun HomeBottomBar(
    selectedTab: HomeTab,
    onTabSelected: (HomeTab) -> Unit
) {
    val colors = AppTheme.colors

    Surface(
        color = colors.backgroundPrimary.copy(alpha = 0.95f),
        modifier = Modifier
            .drawBehind {
                drawLine(
                    color = colors.utilityUiBorder.copy(alpha = 0.5f),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx()
                )
            }
    ) {
        NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            modifier = Modifier.windowInsetsPadding(NavigationBarDefaults.windowInsets)
        ) {
            HomeNavigationBarItem(
                selected = selectedTab == HomeTab.WALLET,
                onClick = { onTabSelected(HomeTab.WALLET) },
                icon = Icons.Default.AccountBalanceWallet,
                label = stringResource(Res.string.bottom_item_wallet)
            )
            HomeNavigationBarItem(
                selected = selectedTab == HomeTab.MARKET,
                onClick = { onTabSelected(HomeTab.MARKET) },
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                label = stringResource(Res.string.bottom_item_market)
            )
            HomeNavigationBarItem(
                selected = selectedTab == HomeTab.PORTFOLIO,
                onClick = { onTabSelected(HomeTab.PORTFOLIO) },
                icon = Icons.Default.PieChart,
                label = stringResource(Res.string.bottom_item_portfolio)
            )
            HomeNavigationBarItem(
                selected = selectedTab == HomeTab.APPS,
                onClick = { onTabSelected(HomeTab.APPS) },
                icon = Icons.Default.Apps,
                label = stringResource(Res.string.bottom_item_apps)
            )
            HomeNavigationBarItem(
                selected = selectedTab == HomeTab.SETTINGS,
                onClick = { onTabSelected(HomeTab.SETTINGS) },
                icon = Icons.Default.Settings,
                label = stringResource(Res.string.bottom_item_setting)
            )
        }
    }
}

@Composable
private fun RowScope.HomeNavigationBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    badgeCount: Int = 0
) {
    val colors = AppTheme.colors

    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            BadgedBox(
                badge = {
                    if (badgeCount > 0) {
                        Badge { Text(badgeCount.toString()) }
                    }
                }
            ) {
                // The label below names the tab; a second name would be read out twice.
                Icon(icon, contentDescription = null)
            }
        },
        label = { TabLabel(label) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = colors.primary,
            selectedTextColor = colors.primary,
            unselectedIconColor = colors.textTertiary,
            unselectedTextColor = colors.textTertiary,
            indicatorColor = colors.primary.copy(alpha = 0.1f)
        )
    )
}

/**
 * Five labels share the width of a phone, so they grow only a little with the font size: any
 * larger and the words break. The icon, and the screen's own title, carry the rest.
 */
@Composable
private fun TabLabel(text: String) {
    val density = LocalDensity.current
    val limited = Density(density.density, density.fontScale.coerceAtMost(MAX_TAB_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides limited) { Text(text, maxLines = 1) }
}

private const val MAX_TAB_FONT_SCALE = 1.2f
