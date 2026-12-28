package com.kmp.base.feature.wallet.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.action_back
import com.kmp.base.core.ui.mvi.CollectUiActions
import com.kmp.base.core.ui.action_retry
import com.kmp.base.core.ui.activity_end
import com.kmp.base.core.ui.activity_load_failed
import com.kmp.base.core.ui.activity_today
import com.kmp.base.core.ui.activity_yesterday
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.wallet_activity
import com.kmp.base.feature.wallet.data.Transaction
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

@Composable
internal fun ActivityScreen(viewModel: ActivityViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    CollectUiActions(viewModel)
    val list = rememberLazyListState()
    // Ask for the next page a few rows before the end. Read from one layout pass: with the
    // footer alone on screen (before the first page) every position is "near the end".
    LaunchedEffect(list) {
        snapshotFlow {
            val info = list.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 1 && last >= info.totalItemsCount - PREFETCH_ROWS
        }.distinctUntilChanged()
            .filter { it }
            .collect { viewModel.loadMore() }
    }

    Column(Modifier.fillMaxSize().background(AppTheme.colors.backgroundPrimary).systemBarsPadding()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = viewModel::back) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.action_back))
            }
            Text(
                stringResource(Res.string.wallet_activity),
                style = AppTheme.typography.h2,
                fontWeight = FontWeight.Bold,
            )
        }
        val days = remember(state.page.items) { groupByDay(state.page.items) }
        LazyColumn(state = list, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            days.forEach { (day, transactions) ->
                item(key = "day-$day") { DayHeader(day) }
                items(transactions, key = { it.id }) { TransactionRow(it, Modifier.animateItem()) }
            }
            // No key: a keyed footer becomes the scroll anchor while pages are inserted above
            // it, so the list followed it to the bottom and loaded every page on opening.
            item { Footer(state, onRetry = viewModel::retry) }
        }
    }
}

@Composable
private fun DayHeader(day: LocalDate) {
    val today = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())
    val label = when (day) {
        today -> stringResource(Res.string.activity_today)
        today.minus(DatePeriod(days = 1)) -> stringResource(Res.string.activity_yesterday)
        else -> day.toString()
    }
    Text(
        label,
        modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
        style = AppTheme.typography.smallBold,
        color = AppTheme.colors.textTertiary,
    )
}

@Composable
private fun Footer(
    state: ActivityState,
    onRetry: () -> Unit,
) {
    when {
        state.page.isLoading -> {
            Centered { CircularProgressIndicator(color = AppTheme.colors.primary) }
        }

        state.page.error != null -> {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Note(stringResource(Res.string.activity_load_failed))
                TextButton(onClick = onRetry) { Text(stringResource(Res.string.action_retry)) }
            }
        }

        state.page.isLastPage -> {
            Note(stringResource(Res.string.activity_end))
        }
    }
}

private const val PREFETCH_ROWS = 4

internal fun groupByDay(items: List<Transaction>): List<Pair<LocalDate, List<Transaction>>> {
    val zone = TimeZoneContext.System.currentTimeZone()
    return items.groupBy { it.time.toLocalDateTime(zone).date }.toList()
}
