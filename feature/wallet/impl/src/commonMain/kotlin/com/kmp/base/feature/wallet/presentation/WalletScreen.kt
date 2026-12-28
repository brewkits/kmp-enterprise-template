package com.kmp.base.feature.wallet.presentation

import com.kmp.base.core.ui.component.isLargeFont
import com.kmp.base.core.ui.component.SideBySide
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.Res
import com.kmp.base.core.feature.FeatureToggleService
import com.kmp.base.core.feature.Feature
import androidx.compose.runtime.remember
import com.kmp.base.core.ui.wallet_transfers_paused
import androidx.compose.ui.semantics.contentDescription
import com.kmp.base.core.ui.mvi.CollectUiActions
import com.kmp.base.core.ui.action_retry
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.wallet_activity
import com.kmp.base.core.ui.wallet_investments
import com.kmp.base.core.ui.wallet_investments_caption
import com.kmp.base.core.ui.wallet_load_failed
import com.kmp.base.core.ui.wallet_no_activity
import com.kmp.base.core.ui.wallet_recent_activity
import com.kmp.base.core.ui.wallet_see_all
import com.kmp.base.core.ui.wallet_showing_saved
import com.kmp.base.core.ui.wallet_send
import com.kmp.base.core.ui.wallet_total_balance
import com.kmp.base.feature.wallet.data.Account
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun WalletScreen(
    viewModel: WalletViewModel = koinViewModel(),
    transfersEnabled: Boolean = rememberTransfersEnabled(),
) {
    val state by viewModel.state.collectAsState()
    CollectUiActions(viewModel)
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(AppTheme.colors.backgroundPrimary),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            BalanceCard(
                state = state,
                onSend = viewModel::openSend,
                onActivity = viewModel::openActivity,
                canSend = transfersEnabled,
            )
        }
        if (!transfersEnabled) item { Note(stringResource(Res.string.wallet_transfers_paused)) }
        if (state.showingSaved) item { Note(stringResource(Res.string.wallet_showing_saved)) }
        state.lastSent?.let { receipt -> item { SentBanner(receipt) } }
        if (state.queued.isNotEmpty()) {
            item { QueuedHeader(onSendNow = viewModel::sendQueuedNow) }
            items(state.queued, key = { "queued-" + it.idempotencyKey }) {
                QueuedRow(it, onCancel = { viewModel.cancelQueued(it) }, Modifier.animateItem())
            }
        }
        items(state.unsent, key = { "unsent-" + it.transfer.idempotencyKey }) {
            val key = it.transfer.idempotencyKey
            UnsentRow(it, onDismiss = { viewModel.dismissUnsent(key) }, Modifier.animateItem())
        }
        state.investments?.let { total -> item { InvestmentsCard(total.format()) } }
        item { RecentHeader(onSeeAll = viewModel::openActivity) }
        when {
            state.loading && state.recent.isEmpty() -> {
                item { Centered { CircularProgressIndicator(color = AppTheme.colors.primary) } }
            }

            state.loadFailed && state.recent.isEmpty() -> {
                item { LoadFailed(onRetry = viewModel::load) }
            }

            state.recent.isEmpty() -> {
                item { Note(stringResource(Res.string.wallet_no_activity)) }
            }

            else -> {
                items(state.recent, key = { it.id }) { TransactionRow(it, Modifier.animateItem()) }
            }
        }
    }
    state.send?.let { form -> SendSheet(form, viewModel) }
}

@Composable
private fun BalanceCard(
    state: WalletState,
    onSend: () -> Unit,
    onActivity: () -> Unit,
    canSend: Boolean,
) {
    val primary = state.accounts.firstOrNull()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(AppTheme.brand.primary, AppTheme.brand.secondary)))
            .padding(24.dp),
    ) {
        Text(
            stringResource(Res.string.wallet_total_balance),
            color = Color.White.copy(alpha = 0.92f),
            style = AppTheme.typography.body,
        )
        Text(
            primary?.let { animatedMoney(it.balance) } ?: "—",
            modifier = Modifier.testTag("wallet_total_balance"),
            color = Color.White,
            style = AppTheme.typography.h1,
            fontWeight = FontWeight.ExtraBold,
        )
        state.accounts.drop(1).forEach { OtherAccount(it) }
        Spacer(Modifier.height(20.dp))
        if (isLargeFont()) {
            HeroButtons(onSend, onActivity, canSend, Modifier.fillMaxWidth())
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroButtons(onSend, onActivity, canSend, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroButtons(
    onSend: () -> Unit,
    onActivity: () -> Unit,
    canSend: Boolean,
    modifier: Modifier,
) {
    Button(
        onClick = onSend,
        enabled = canSend,
        modifier = modifier.testTag("wallet_send"),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = AppTheme.brand.primary,
        ),
    ) {
        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(Res.string.wallet_send), fontWeight = FontWeight.Bold)
    }
    OutlinedButton(onClick = onActivity, modifier = modifier) {
        Icon(Icons.Filled.History, contentDescription = null, tint = Color.White)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(Res.string.wallet_activity), color = Color.White)
    }
}

@Composable
private fun OtherAccount(account: Account) {
    Text(
        account.balance.format(),
        color = Color.White.copy(alpha = 0.92f),
        style = AppTheme.typography.bodyBold,
    )
}

@Composable
private fun InvestmentsCard(total: String) {
    SideBySide(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppTheme.colors.backgroundSecondary)
            .padding(18.dp),
        start = {
            Text(stringResource(Res.string.wallet_investments), style = AppTheme.typography.bodyBold)
            Text(
                stringResource(Res.string.wallet_investments_caption),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.textTertiary,
            )
        },
        end = { Text(total, style = AppTheme.typography.h3, fontWeight = FontWeight.Bold) },
    )
}

@Composable
private fun RecentHeader(onSeeAll: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.wallet_recent_activity),
            style = AppTheme.typography.h3,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onSeeAll) {
            Text(stringResource(Res.string.wallet_see_all), color = AppTheme.colors.primary)
        }
    }
}

@Composable
private fun LoadFailed(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Note(stringResource(Res.string.wallet_load_failed))
        TextButton(onClick = onRetry) { Text(stringResource(Res.string.action_retry)) }
    }
}

@Composable
internal fun Note(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        style = AppTheme.typography.body,
        color = AppTheme.colors.textTertiary,
    )
}

@Composable
internal fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { content() }
}

/**
 * The transfers kill switch as the app last fetched it, re-read whenever the config changes.
 * It only hides the button: the backend refuses a transfer itself while paused. True where no
 * toggle service is set up (previews, UI tests).
 */
@Composable
private fun rememberTransfersEnabled(): Boolean {
    val toggles = remember {
        org.koin.mp.KoinPlatformTools
            .defaultContext()
            .getOrNull()
            ?.getOrNull<FeatureToggleService>()
    } ?: return true
    val revision by toggles.revision.collectAsState()
    return remember(revision) { toggles.isEnabled(Feature.TRANSFERS_ENABLED) }
}
