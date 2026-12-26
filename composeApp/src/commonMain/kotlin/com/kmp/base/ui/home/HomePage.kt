package com.kmp.base.ui.home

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
import androidx.compose.material.icons.filled.Star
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
import com.kmp.base.core.common.model.AppUiType
import com.kmp.base.core.common.model.LocalAppUiType
import com.kmp.base.core.ui.Res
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
    com.kmp.base.ui.privacy
        .ConsentPrompt(koinInject())

    CompositionLocalProvider(LocalAppUiType provides state.uiType) {
        Scaffold(
            topBar = {
                if (activeMiniApp == null) {
                    HomeTopBar(
                        selectedType = state.uiType,
                        onTypeSelected = { viewModel.toggleUiType(it) }
                    )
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
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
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

@Composable
private fun HomeTopBar(
    selectedType: AppUiType,
    onTypeSelected: (AppUiType) -> Unit,
    navigator: com.kmp.base.core.navigation.Navigator = koinInject(),
    environment: Environment = koinInject()
) {
    val isShowcaseEnabled = environment.flavor == AppFlavor.DEMO || environment.flavor == AppFlavor.DEV
    val colors = AppTheme.colors
    Surface(
        color = colors.backgroundPrimary.copy(alpha = 0.9f),
        modifier = Modifier.statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Spacer to balance the star button
            Spacer(Modifier.width(48.dp))

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(colors.backgroundSecondary)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                UiTypeButton(
                    label = "KMP Compose",
                    selected = selectedType == AppUiType.KMP_COMPOSE,
                    onClick = { onTypeSelected(AppUiType.KMP_COMPOSE) }
                )
                // A placeholder for the architecture showcase, not a product feature.
                if (isShowcaseEnabled) {
                    UiTypeButton(
                        label = "Native UI",
                        selected = selectedType == AppUiType.NATIVE,
                        onClick = { onTypeSelected(AppUiType.NATIVE) }
                    )
                }
            }

            // Developer showcase, kept out of staging and production.
            if (isShowcaseEnabled) {
                IconButton(onClick = { navigator.navigateTo(com.kmp.base.core.navigation.NavRoute.SynergyDemo) }) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = "Showcase",
                        tint = colors.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun UiTypeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val backgroundColor = if (selected) colors.primary else Color.Transparent
    val contentColor = if (selected) Color.White else colors.textSecondary

    Box(
        modifier = Modifier
            // At least 48dp to touch, and announced as a selectable tab: it was a bare clickable
            // about 32dp tall with no role or selected state for screen readers.
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(backgroundColor)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AppTheme.typography.footnote,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = contentColor
        )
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
                Icon(icon, contentDescription = label)
            }
        },
        label = { Text(label) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = colors.primary,
            selectedTextColor = colors.primary,
            unselectedIconColor = colors.textTertiary,
            unselectedTextColor = colors.textTertiary,
            indicatorColor = colors.primary.copy(alpha = 0.1f)
        )
    )
}
