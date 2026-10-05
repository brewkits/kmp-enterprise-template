package com.kmp.base.feature.market.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.common.money.MoneyFormatter
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.theme.BrewKitsPrimary
import com.kmp.base.core.ui.theme.BrewKitsAccent
import com.kmp.base.core.ui.theme.BrewKitsError
import com.kmp.base.core.ui.components.BrewKitsLogo
import com.kmp.base.core.ui.util.subtleNoise
import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import org.koin.compose.viewmodel.koinViewModel
import org.jetbrains.compose.resources.stringResource
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.*

import com.kmp.base.core.common.model.AppUiType
import com.kmp.base.core.ui.components.NativeFeaturePlaceholder

import com.kmp.base.core.common.model.LocalAppUiType

@Composable
fun MarketPage(viewModel: MarketViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    val uiType = LocalAppUiType.current

    if (uiType == AppUiType.NATIVE) {
        NativeFeaturePlaceholder(
            featureName = "Market Data",
            dataSummary = "Monitoring ${state.items.size} assets",
            uiType = uiType
        )
        return
    }
    val colors = AppTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
            .subtleNoise()
    ) {
        // Glassmorphism Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BrewKitsLogo(modifier = Modifier.size(32.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.market_header_title),
                        style = AppTheme.typography.h2,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Real-time Terminal • v1.0",
                        style = AppTheme.typography.caption,
                        color = colors.primary.copy(alpha = 0.7f)
                    )
                }
                ConnectionStateBadge(state.connectionState)
            }
        }

        // Quick Stats Row
        MarketStatsRow(state)

        // Asset List Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(Res.string.market_asset_pair), style = AppTheme.typography.footnote)
            Text(stringResource(Res.string.market_price_change), style = AppTheme.typography.footnote)
        }

        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrewKitsPrimary)
            }
        } else {
            LazyColumn(
                // Stable handle for UI automation (:benchmark scroll benchmark).
                modifier = Modifier.testTag("market_list"),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                items(state.items, key = { it.id }) { item ->
                    MarketItemRow(item)
                }
            }
        }
    }
}

@Composable
private fun MarketStatsRow(state: MarketState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCard("Market Cap", "$1.2T", Modifier.weight(1f))
        StatCard("Volume", "$45B", Modifier.weight(1f))
        StatCard("Active", "${state.items.size}", Modifier.weight(1f))
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = colors.backgroundPrimarySurface),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Text(label, style = AppTheme.typography.caption, color = colors.textTertiary)
            Text(value, style = AppTheme.typography.bodyBold, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MarketItemRow(item: MarketItem) {
    val colors = AppTheme.colors

    // Accessibility: TalkBack reads the full row as one semantic unit
    val changeText = MoneyFormatter.formatPercent(item.changePercent)
    val a11yDescription = "${item.name}, ${item.symbol}, " +
        "Price: ${Money.fromDollars(item.currentPrice).format()}, " +
        "Change: $changeText"

    // Animate background color on price change
    val backgroundColor by animateColorAsState(
        targetValue = if (item.isTrendingUp) colors.primary.copy(alpha = 0.05f) else colors.utilityNegative.copy(alpha = 0.05f),
        animationSpec = tween(durationMillis = 300)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .semantics { contentDescription = a11yDescription }, // POLISH-02
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primary.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                item.symbol.take(1),
                fontWeight = FontWeight.Bold,
                color = colors.primary
            )
        }

        Spacer(Modifier.width(16.dp))

        // Name & Symbol
        Column(modifier = Modifier.weight(1f)) {
            Text(item.symbol, style = AppTheme.typography.bodyBold, fontWeight = FontWeight.Bold)
            Text(item.name, style = AppTheme.typography.caption, color = colors.textTertiary)
        }

        // Price & Change
        Column(horizontalAlignment = Alignment.End) {
            Text(
                Money.fromDollars(item.currentPrice).format(),
                style = AppTheme.typography.bodyBold,
                fontWeight = FontWeight.ExtraBold
            )

            val changePct = MoneyFormatter.formatPercent(item.changePercent)
            val changeColor = if (item.changePercent >= 0) BrewKitsAccent else BrewKitsError

            Text(
                changePct,
                style = AppTheme.typography.footnote,
                color = changeColor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ConnectionStateBadge(state: WebSocketConnectionState) {
    val (dotColor, label) = when (state) {
        is WebSocketConnectionState.Connected -> BrewKitsAccent to "LIVE"
        is WebSocketConnectionState.Connecting -> BrewKitsPrimary to "CONNECTING"
        is WebSocketConnectionState.Reconnecting -> BrewKitsPrimary to "RETRY ${state.attemptNumber}"
        is WebSocketConnectionState.Error -> BrewKitsError to "ERROR"
        is WebSocketConnectionState.Disconnected -> BrewKitsError to "OFFLINE"
    }
    val animatedColor by animateColorAsState(
        targetValue = dotColor,
        animationSpec = tween(durationMillis = 400),
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(animatedColor),
        )
        Text(
            text = label,
            style = AppTheme.typography.footnote,
            color = animatedColor,
            fontWeight = FontWeight.Bold,
        )
    }
}
