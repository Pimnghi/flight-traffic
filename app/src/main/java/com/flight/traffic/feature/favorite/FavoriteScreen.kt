package com.flight.traffic.feature.favorite

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.domain.model.RouteKey
import com.flight.traffic.ui.TransitLabel
import com.flight.traffic.ui.TrafficStatus
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.flight.traffic.domain.model.TransitKey
import com.flight.traffic.domain.model.directionLabel

@Composable
internal fun FavoriteScreen(
    state: FavoriteState,
    demo: Boolean,
    onOpen: (TransitKey) -> Unit,
    onRemove: (TransitKey) -> Unit,
    onReload: () -> Unit,
) {
    var showStops by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(stringResource(R.string.saved_title), style = MaterialTheme.typography.headlineLarge)
                if (demo) Text(stringResource(R.string.demo_notice), color = MaterialTheme.colorScheme.primary)
            }
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !showStops,
                        onClick = { showStops = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text(stringResource(R.string.saved_routes, state.routes.size)) }
                    SegmentedButton(
                        selected = showStops,
                        onClick = { showStops = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text(stringResource(R.string.saved_stops, state.stops.size)) }
                }
            }
            if (state.failed) {
                item { FavoriteError(onReload) }
            } else if (state.busy) {
                item { TrafficStatus(stringResource(R.string.loading_favorites), loading = true) }
            }
            val empty = if (showStops) state.stops.isEmpty() else state.routes.isEmpty()
            if (empty && !state.busy && !state.failed) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_favorite), null, Modifier.size(40.dp), MaterialTheme.colorScheme.primary)
                        Text(
                            stringResource(if (showStops) R.string.saved_stops_empty else R.string.favorites_empty),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(stringResource(R.string.saved_hint), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else if (showStops) {
                items(state.stops) { stop ->
                    val location = if (stop.latitude != null && stop.longitude != null) {
                        stringResource(R.string.coordinates, stop.latitude, stop.longitude)
                    } else "站点编号 ${stop.key.id}"
                    FavoriteRow(stop.key, stop.name, if (demo) null else location, !state.busy, onOpen, onRemove)
                }
            } else {
                items(state.routes) { route ->
                    FavoriteRow(route.key, route.name, route.directionLabel(), !state.busy, onOpen, onRemove)
                }
            }
        }
    }
}

@Composable
private fun FavoriteRow(
    key: TransitKey,
    name: String,
    subtitle: String?,
    enabled: Boolean,
    onOpen: (TransitKey) -> Unit,
    onRemove: (TransitKey) -> Unit,
) {
    Surface(shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TransitLabel(
                if (key is RouteKey) R.drawable.ic_bus else R.drawable.ic_pin,
                name,
                Modifier.weight(1f).clickable { onOpen(key) }.padding(start = 14.dp, top = 14.dp, bottom = 14.dp),
            ) {
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val label = stringResource(R.string.remove_saved_label, listOfNotNull(name, subtitle).joinToString(" "))
            TextButton(
                onClick = { onRemove(key) },
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = label },
            ) {
                Text(stringResource(R.string.remove_item))
            }
        }
    }
}

@Composable
internal fun FavoriteError(onReload: () -> Unit) {
    TrafficStatus(stringResource(R.string.saved_failed), error = true, onRetry = onReload)
}
