package com.kmp.base.feature.portfolio.presentation

import com.kmp.base.core.ui.component.SideBySide
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.sizeIn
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.common.money.MoneyFormatter
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.util.subtleNoise
import com.kmp.base.feature.portfolio.api.model.PortfolioAsset
import org.koin.compose.viewmodel.koinViewModel
import org.jetbrains.compose.resources.stringResource
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.*

@Composable
fun PortfolioPage(viewModel: PortfolioViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()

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
                CircularProgressIndicator(color = AppTheme.colors.primary)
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
                        colors = listOf(AppTheme.brand.primary, AppTheme.brand.secondary)
                    )
                ).padding(24.dp)
        ) {
            Column {
                Text(
                    stringResource(Res.string.portfolio_total_balance),
                    color = Color.White.copy(alpha = 0.92f),
                    style = AppTheme.typography.caption
                )
                Text(
                    state.portfolio?.totalBalance?.format() ?: Money.zero(Currency.USD).format(),
                    color = Color.White,
                    style = AppTheme.typography.h1,
                    fontWeight = FontWeight.Black
                )

                Spacer(Modifier.height(16.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.portfolio_available_cash),
                            color = Color.White.copy(alpha = 0.92f),
                            style = AppTheme.typography.caption
                        )
                        Text(
                            state.portfolio?.availableCash?.format() ?: Money.zero(Currency.USD).format(),
                            color = Color.White,
                            style = AppTheme.typography.bodyBold,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val dailyChangePct = state.portfolio?.dailyChangePercent ?: 0.0

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            stringResource(Res.string.portfolio_daily_change),
                            color = Color.White.copy(alpha = 0.92f),
                            style = AppTheme.typography.caption
                        )
                        Text(
                            MoneyFormatter.formatPercent(dailyChangePct),
                            // The sign says which way it went: green or red is unreadable on this card.
                            color = Color.White,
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.backgroundPrimarySurface)
            .padding(16.dp)
            // One stop for a screen reader, which reads the texts in order.
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                .clearAndSetSemantics {} // an ornament: the symbol is read below
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primary.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Text(asset.symbol.take(1), fontWeight = FontWeight.Bold, color = colors.primary)
        }

        Spacer(Modifier.width(16.dp))

        SideBySide(
            modifier = Modifier.weight(1f),
            start = {
                Text(asset.name, style = AppTheme.typography.bodyBold, fontWeight = FontWeight.Bold)
                Text(
                    "${asset.quantity} ${asset.symbol}",
                    style = AppTheme.typography.caption,
                    color = colors.textTertiary,
                )
            },
            end = {
                Text(asset.totalValue.format(), style = AppTheme.typography.bodyBold, fontWeight = FontWeight.Bold)
                Text(
                    plPct,
                    color = if (asset.profitLossPercent >= 0) colors.utilityPositive else colors.utilityNegative,
                    style = AppTheme.typography.footnote
                )
            },
        )
    }
}
