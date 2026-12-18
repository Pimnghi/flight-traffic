package com.flight.traffic.feature.search

import com.flight.traffic.domain.model.routeDisplayName
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.feature.settings.CardNote
import com.flight.traffic.domain.model.RouteKey
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import com.flight.traffic.ui.HeaderTab
import com.flight.traffic.feature.settings.SettingsGroup
import com.flight.traffic.feature.settings.SettingsTextInset
import com.flight.traffic.ui.MenuChevron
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
) {
    Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader(stringResource(R.string.search_title), onBack, stringResource(R.string.back_home)) {
            Surface(Modifier.padding(end = 8.dp), shape = CircleShape) {
                Row(Modifier.selectableGroup()) {
                    HeaderTab(R.drawable.ic_bus, stringResource(R.string.routes), input.mode == SearchKind.ROUTE) {
                        onMode(SearchKind.ROUTE)
                    }
                    HeaderTab(R.drawable.ic_pin, stringResource(R.string.stops), input.mode == SearchKind.STOP) {
                        onMode(SearchKind.STOP)
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = SecondaryContentPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { QueryField(input, state.demo, onEdit, onSubmit) }
            if (state.demo) item { Text(stringResource(R.string.demo_help), style = MaterialTheme.typography.bodyMedium) }
            if (!showRecent) return@LazyColumn
            if (state.historyFailed) {
                item { TrafficStatus(stringResource(R.string.history_failed), error = true, onRetry = onReload) }
            }
            if (state.history.isEmpty()) return@LazyColumn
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
internal fun SearchResultsPage(
    state: SearchState,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
    onDetail: (SearchResult) -> Unit,
) {
    LoadingPage(state.results == Results.Loading, header = {
        TrafficHeader(stringResource(R.string.search_results), onBack, "返回搜索页")
    }) {
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = SecondaryContentPadding,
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
                        SearchResultCard(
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
internal fun SearchResultCard(
    name: String,
    route: Boolean,
    direction: String? = null,
    note: String? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(if (route) "onlineRow" else "stationRow"),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            Modifier.padding(horizontal = SettingsTextInset, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painterResource(if (route) R.drawable.ic_bus else R.drawable.ic_pin),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(0.35f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                if (note != null) Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!direction.isNullOrBlank()) {
                Text(
                    direction,
                    Modifier.weight(0.65f).testTag("onlineDirection"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun HistoryLinkRow(onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen)
            .padding(horizontal = SettingsTextInset, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(R.drawable.ic_history), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.all_history), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        MenuChevron(Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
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
        LazyColumn(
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
    Box(Modifier.padding(end = 4.dp)) {
        HeaderIconButton(
            icon = R.drawable.ic_trash,
            label = label,
            onClick = { confirming = true },
            tint = MaterialTheme.colorScheme.error,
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
        ).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painterResource(if (route) R.drawable.ic_bus else R.drawable.ic_pin),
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
    }
}
