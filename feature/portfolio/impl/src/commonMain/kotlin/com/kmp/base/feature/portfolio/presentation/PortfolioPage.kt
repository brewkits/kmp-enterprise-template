package com.kmp.base.feature.portfolio.presentation

import com.kmp.base.core.ui.portfolio_your_assets
import com.kmp.base.core.ui.portfolio_daily_change
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.common.money.MoneyFormatter
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.theme.BrewKitsPrimary
import com.kmp.base.core.ui.theme.BrewKitsAccent
import com.kmp.base.core.ui.util.subtleNoise
import com.kmp.base.feature.portfolio.api.model.PortfolioAsset
import org.koin.compose.viewmodel.koinViewModel
import org.jetbrains.compose.resources.stringResource
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.*

import com.kmp.base.core.common.model.AppUiType
import com.kmp.base.core.ui.components.NativeFeaturePlaceholder

import com.kmp.base.core.common.model.LocalAppUiType

@Composable
fun PortfolioPage(viewModel: PortfolioViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    val uiType = LocalAppUiType.current

    if (uiType == AppUiType.NATIVE) {
        NativeFeaturePlaceholder(
            featureName = "Portfolio Details",
            dataSummary = "Balance: ${state.portfolio?.totalBalance?.format() ?: "$0.00"}",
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
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(Res.string.portfolio_header_title),
                style = AppTheme.typography.h2,
                fontWeight = FontWeight.ExtraBold
            )
        }

        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrewKitsPrimary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Balance Card
                item {
                    BalanceCard(state)
                }

                // Asset List Header
                item {
                    Text(
                        stringResource(Res.string.portfolio_your_assets),
                        style = AppTheme.typography.h3,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                // Assets
                items(
                    items = state.portfolio?.assets ?: emptyList(),
                    key = { it.symbol }
                ) { asset ->
                    AssetRow(asset)
                }
            }
        }
    }
}

@Composable
private fun BalanceCard(state: PortfolioState) {
    val colors = AppTheme.colors
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(colors.primary, colors.primary.copy(alpha = 0.8f))
                    )
                ).padding(24.dp)
        ) {
            Column {
                Text(
                    stringResource(Res.string.portfolio_total_balance),
                    color = Color.White.copy(alpha = 0.7f),
                    style = AppTheme.typography.caption
                )
                Text(
                    state.portfolio?.totalBalance?.format() ?: "$0.00",
                    color = Color.White,
                    style = AppTheme.typography.h1,
                    fontWeight = FontWeight.Black
                )

                Spacer(Modifier.height(16.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.portfolio_available_cash),
                            color = Color.White.copy(alpha = 0.7f),
                            style = AppTheme.typography.caption
                        )
                        Text(
                            state.portfolio?.availableCash?.format() ?: "$0.00",
                            color = Color.White,
                            style = AppTheme.typography.bodyBold,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val dailyChangePct = state.portfolio?.dailyChangePercent ?: 0.0
                    val changeColor = if (dailyChangePct >= 0) Color(0xFF00C853) else Color(0xFFFF5252)

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            stringResource(Res.string.portfolio_daily_change),
                            color = Color.White.copy(alpha = 0.7f),
                            style = AppTheme.typography.caption
                        )
                        Text(
                            MoneyFormatter.formatPercent(dailyChangePct),
                            color = changeColor,
                            style = AppTheme.typography.bodyBold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetRow(asset: PortfolioAsset) {
    val colors = AppTheme.colors
    val plPct = MoneyFormatter.formatPercent(asset.profitLossPercent)
    val a11yDescription = "${asset.name}: ${asset.currentPrice.format()}, P&L $plPct"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.backgroundPrimarySurface)
            .padding(16.dp)
            .semantics { contentDescription = a11yDescription }, // POLISH-02
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primary.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Text(asset.symbol.take(1), fontWeight = FontWeight.Bold, color = colors.primary)
        }

        Spacer(Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(asset.name, style = AppTheme.typography.bodyBold, fontWeight = FontWeight.Bold)
            Text("${asset.quantity} ${asset.symbol}", style = AppTheme.typography.caption, color = colors.textTertiary)
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(asset.totalValue.format(), style = AppTheme.typography.bodyBold, fontWeight = FontWeight.Bold)
            Text(
                plPct,
                color = if (asset.profitLossPercent >= 0) BrewKitsAccent else Color.Red,
                style = AppTheme.typography.footnote
            )
        }
    }
}
