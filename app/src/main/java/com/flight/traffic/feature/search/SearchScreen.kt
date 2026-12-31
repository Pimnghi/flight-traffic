package com.flight.traffic.feature.search

import com.flight.traffic.domain.model.routeDisplayName
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import com.flight.traffic.ui.SecondaryLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.flight.traffic.ui.cardRow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.feature.settings.CardNote
import com.flight.traffic.domain.model.RouteKey
import com.flight.traffic.ui.TransitCard
import com.flight.traffic.ui.TrafficStatus
import com.flight.traffic.ui.SecondaryContentPadding
import com.flight.traffic.ui.TrafficHeader
import com.flight.traffic.ui.LoadingPage
import com.flight.traffic.ui.HeaderIconButton
import com.flight.traffic.domain.model.HistoryEntry
import com.flight.traffic.domain.model.SearchKind
import com.flight.traffic.data.repository.SearchResult
import com.flight.traffic.feature.home.HomeUiState
import com.flight.traffic.feature.home.QueryField
import com.flight.traffic.feature.navigation.SlidingTab
import com.flight.traffic.ui.HeaderTabs
import com.flight.traffic.feature.settings.SettingsGroup
import com.flight.traffic.feature.settings.SettingsTextInset
import com.flight.traffic.feature.settings.SettingsChevron
import androidx.compose.foundation.clickable

@Composable
internal fun SearchScreen(
    input: HomeUiState,
    showRecent: Boolean,
    state: SearchState,
    onBack: () -> Unit,
    onMode: (SearchKind) -> Unit,
    onEdit: (String) -> Unit,
    onSubmit: () -> Unit,
    onRepeat: (HistoryEntry) -> Unit,
    onAllHistory: () -> Unit,
    onReload: () -> Unit,
    results: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader(stringResource(R.string.search_title), onBack, stringResource(R.string.back_home)) {
            Box(Modifier.padding(end = 8.dp)) {
                HeaderTabs(
                    items = listOf(
                        SlidingTab(R.string.route_type, description = stringResource(R.string.routes)),
                        SlidingTab(R.string.stop_type, description = stringResource(R.string.stops)),
                    ),
                    selected = if (input.mode == SearchKind.ROUTE) 0 else 1,
                    modifier = Modifier.width(141.dp).testTag("searchTabs"),
                    indicatorTag = "searchIndicator",
                    onSelect = { onMode(if (it == 0) SearchKind.ROUTE else SearchKind.STOP) },
                )
            }
        }
        Box(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
            QueryField(input, state.demo, onEdit, onSubmit)
        }
        Spacer(Modifier.height(12.dp))
        if (results != null) {
            results()
            return@Column
        }
        SecondaryLazyColumn(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = SecondaryContentPadding,
            underHeader = false,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.demo) item { Text(stringResource(R.string.demo_help), style = MaterialTheme.typography.bodyMedium) }
            if (!showRecent) return@SecondaryLazyColumn
            if (state.historyFailed) {
                item { TrafficStatus(stringResource(R.string.history_failed), error = true, onRetry = onReload) }
            }
            if (state.history.isEmpty()) return@SecondaryLazyColumn
            item {
                Column(Modifier.padding(top = 16.dp)) {
                    SettingsGroup(R.string.recent) {
                        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                            Column {
                                state.history.take(RECENT_COUNT).forEach { entry ->
                                    HistoryRow(entry, onRepeat)
                                    HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                                }
                                HistoryLinkRow(onAllHistory)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SearchResults(
    state: SearchState,
    onSubmit: () -> Unit,
    onDetail: (SearchResult) -> Unit,
) {
    LoadingPage(state.results == Results.Loading, header = {}) {
        SecondaryLazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = SecondaryContentPadding,
            underHeader = false,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.demo) item { Text(stringResource(R.string.demo_notice), color = MaterialTheme.colorScheme.primary) }
            when (val results = state.results) {
                Results.Idle, Results.Loading -> Unit
                Results.Failed -> item {
                    TrafficStatus(stringResource(R.string.search_failed), error = true, onRetry = onSubmit)
                }
                is Results.Ready -> {
                    if (results.items.isEmpty()) item { TrafficStatus(stringResource(R.string.no_results)) }
                    items(results.items) { result ->
                        val route = result.key is RouteKey
                        TransitCard(
                            name = if (route) result.title.routeDisplayName() else result.title,
                            route = route,
                            direction = if (route) result.subtitle else null,
                            onClick = { onDetail(result) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryLinkRow(onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen)
            .cardRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(R.drawable.ic_history), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.all_history), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        SettingsChevron()
    }
}

@Composable
internal fun HistoryScreen(
    city: String,
    state: SearchState,
    onBack: () -> Unit,
    onRepeat: (HistoryEntry) -> Unit,
    onDelete: (Long) -> Unit,
    onClear: () -> Unit,
    onReload: () -> Unit,
    onMoreHistory: () -> Unit,
) {
    var pendingId by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader(stringResource(R.string.all_history), onBack) {
            if (state.history.isNotEmpty()) ClearHistoryButton(city, onClear)
        }
        SecondaryLazyColumn(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = SecondaryContentPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.historyFailed) {
                item { TrafficStatus(stringResource(R.string.history_failed), error = true, onRetry = onReload) }
            } else if (state.history.isEmpty()) {
                item { CardNote(stringResource(R.string.recent_empty)) }
            }
            items(state.history, key = { it.id }) { entry ->
                Surface(shape = MaterialTheme.shapes.large) {
                    HistoryRow(entry, onRepeat) { pendingId = entry.id }
                }
            }
            if (state.moreHistory && !state.historyFailed) item {
                TextButton(onClick = onMoreHistory, enabled = !state.expandingHistory, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.more_history))
                }
            }
        }
    }
    state.history.firstOrNull { it.id == pendingId }?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingId = null },
            title = { Text(stringResource(R.string.delete_history_question)) },
            text = {
                val kind = if (entry.kind == SearchKind.ROUTE) R.string.route_type else R.string.stop_type
                Text("${stringResource(kind)} · ${entry.displayKeyword}")
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingId = null
                    onDelete(entry.id)
                }) {
                    Text(stringResource(R.string.delete_entry), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingId = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun ClearHistoryButton(city: String, onClear: () -> Unit) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.clear_history)
    Box(Modifier.padding(end = 8.dp)) {
        HeaderIconButton(
            icon = R.drawable.ic_trash,
            label = label,
            onClick = { confirming = true },
            background = MaterialTheme.colorScheme.error,
        )
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.clear_question, city)) },
            confirmButton = {
                TextButton(onClick = { confirming = false; onClear() }) {
                    Text(stringResource(R.string.confirm_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private val HistoryEntry.displayKeyword: String
    get() = if (kind == SearchKind.ROUTE) keyword.routeDisplayName() else keyword

@Composable
private fun HistoryRow(entry: HistoryEntry, repeat: (HistoryEntry) -> Unit, onLongClick: (() -> Unit)? = null) {
    val route = entry.kind == SearchKind.ROUTE
    Row(
        Modifier.fillMaxWidth().combinedClickable(
            onClick = { repeat(entry) },
            onLongClick = onLongClick,
            onLongClickLabel = onLongClick?.let { stringResource(R.string.remove_history_label, entry.displayKeyword) },
        ).cardRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painterResource(if (route) R.drawable.ic_bus else R.drawable.ic_bus_stop),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(entry.displayKeyword, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(if (route) R.string.route_type else R.string.stop_type),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SettingsChevron()
    }
}
