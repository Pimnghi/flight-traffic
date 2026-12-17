package com.flight.traffic.feature.search

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.clickable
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
import com.flight.traffic.domain.model.RouteKey
import com.flight.traffic.ui.TransitLabel
import com.flight.traffic.ui.TrafficStatus
import com.flight.traffic.ui.TrafficHeader
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.flight.traffic.domain.model.HistoryEntry
import com.flight.traffic.domain.model.SearchKind
import com.flight.traffic.domain.model.TransitKey
import com.flight.traffic.feature.home.HomeUiState
import com.flight.traffic.feature.home.QueryCard

@Composable
internal fun SearchScreen(
    input: HomeUiState,
    showRecent: Boolean,
    state: SearchState,
    onBack: () -> Unit,
    onMode: (SearchKind) -> Unit,
    onEdit: (String) -> Unit,
    onSubmit: () -> Unit,
    onDetail: (TransitKey) -> Unit,
    onRepeat: (HistoryEntry) -> Unit,
    onDelete: (Long) -> Unit,
    onClear: () -> Unit,
    onReload: () -> Unit,
    onMoreHistory: () -> Unit,
) {
    var expanded by rememberSaveable(showRecent) { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val scroll = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(state.results) {
        if (state.results is Results.Loading) scroll.scrollToItem(0)
    }
    Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader(stringResource(R.string.search_title), onBack, stringResource(R.string.back_home))
        LazyColumn(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
            state = scroll,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { QueryCard(input, state.demo, onMode, onEdit, onSubmit) }
            if (state.demo) item { Text(stringResource(R.string.demo_help), style = MaterialTheme.typography.bodyMedium) }
            when (val results = state.results) {
                Results.Idle -> Unit
                Results.Loading -> item { TrafficStatus(stringResource(R.string.loading_search), loading = true) }
                Results.Failed -> item {
                    TrafficStatus(stringResource(R.string.search_failed), error = true, onRetry = onSubmit)
                }
                is Results.Ready -> {
                    item {
                        if (results.items.isEmpty()) {
                            TrafficStatus(stringResource(R.string.no_results))
                        } else {
                            Text(
                                stringResource(R.string.results_count, results.items.size),
                                modifier = Modifier.padding(vertical = 8.dp),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                    items(results.items) { result ->
                        Surface(
                            onClick = { onDetail(result.key) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            TransitLabel(
                                if (result.key is RouteKey) R.drawable.ic_bus else R.drawable.ic_pin,
                                result.title,
                                Modifier.padding(16.dp),
                            ) {
                                if (result.subtitle.isNotBlank()) {
                                    Text(result.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(if (expanded) R.string.history_title else R.string.recent), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (!expanded) {
                        TextButton(onClick = { expanded = true }) { Text(stringResource(R.string.all_history)) }
                    }
                    if (state.history.isNotEmpty() && (expanded || showRecent)) {
                        TextButton(onClick = { confirming = true }) { Text(stringResource(R.string.clear_history)) }
                    }
                }
            }
            if (!showRecent && !expanded) {
                item { Text(stringResource(R.string.history_hidden), style = MaterialTheme.typography.bodyMedium) }
                return@LazyColumn
            }
            if (state.historyFailed) {
                item {
                    TrafficStatus(stringResource(R.string.history_failed), error = true, onRetry = onReload)
                }
            } else if (state.history.isEmpty()) {
                item { TrafficStatus(stringResource(R.string.recent_empty)) }
            }
            val entries = if (expanded) state.history else state.history.take(RECENT_COUNT)
            items(entries, key = { it.id }) { entry -> HistoryRow(entry, onRepeat, onDelete) }
            if (expanded && state.moreHistory && !state.historyFailed) item {
                TextButton(onClick = onMoreHistory, enabled = !state.expandingHistory, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.more_history))
                }
            }
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.clear_question, input.city)) },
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

@Composable
internal fun HistoryRow(entry: HistoryEntry, repeat: (HistoryEntry) -> Unit, delete: ((Long) -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable { repeat(entry) }.padding(vertical = 10.dp)) {
            Text(entry.keyword, maxLines = 2)
            val kind = stringResource(if (entry.kind == SearchKind.ROUTE) R.string.route_type else R.string.stop_type)
            val time = historyTime.format(Instant.ofEpochMilli(entry.searchedAt).atZone(ZoneId.systemDefault()))
            Text("$kind · $time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (delete != null) {
            val label = stringResource(R.string.remove_history_label, entry.keyword)
            TextButton(
                onClick = { delete(entry.id) },
                modifier = Modifier.semantics { contentDescription = label },
            ) { Text(stringResource(R.string.delete_entry)) }
        }
    }
}

private val historyTime = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA)
