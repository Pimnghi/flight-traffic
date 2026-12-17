package com.flight.traffic.feature.favorite

import com.flight.traffic.domain.model.routeDisplayName
import androidx.compose.foundation.clickable
import com.flight.traffic.ui.HeaderTab
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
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
import com.flight.traffic.domain.repository.TransitPlan
import com.flight.traffic.ui.TransitLabel
import com.flight.traffic.ui.PageTitle
import com.flight.traffic.ui.theme.sectionTitle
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
    onPlan: (TransitPlan) -> Unit = {},
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val emptyLabel = when (tab) {
        0 -> R.string.favorites_empty.takeIf { state.routes.isEmpty() }
        1 -> R.string.saved_stops_empty.takeIf { state.stops.isEmpty() }
        else -> R.string.saved_plans_empty.takeIf { state.plans.isEmpty() }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageTitle(R.string.saved, Modifier.weight(1f))
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.selectableGroup()) {
                        HeaderTab(R.drawable.ic_bus, stringResource(R.string.saved_routes, state.routes.size), tab == 0) { tab = 0 }
                        HeaderTab(R.drawable.ic_pin, stringResource(R.string.saved_stops, state.stops.size), tab == 1) { tab = 1 }
                        HeaderTab(R.drawable.ic_transfer, "换乘（${state.plans.size}）", tab == 2) { tab = 2 }
                    }
                }
            }
            LazyColumn(
                Modifier.widthIn(max = 600.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (demo) item { Text(stringResource(R.string.demo_notice), color = MaterialTheme.colorScheme.primary) }
                if (state.failed) {
                    item { FavoriteError(onReload) }
                } else if (state.busy) {
                    item { TrafficStatus(stringResource(R.string.loading_favorites), loading = true) }
                }
                val showStops = tab == 1
                if (tab == 2) {
                    items(state.plans, key = { it.itinerary }) { plan ->
                        Surface(onClick = { onPlan(plan) }, shape = MaterialTheme.shapes.large) {
                            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                                Text("${plan.origin} → ${plan.destination}", style = MaterialTheme.typography.titleMedium)
                                Text(plan.legs.joinToString(" → ") { it.line.routeDisplayName() }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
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
                        val direction = if (route.key in state.reverseKeys && route.origin != null && route.destination != null) {
                            "${route.origin} ↔ ${route.destination}"
                        } else route.directionLabel()
                        FavoriteRow(route.key, route.name.routeDisplayName(), direction, !state.busy, onOpen, onRemove)
                    }
                }
            }
        }
        if (emptyLabel != null && !state.busy && !state.failed) {
            Column(
                Modifier.align(Alignment.Center).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(painterResource(R.drawable.ic_favorite), null, Modifier.size(40.dp), MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(emptyLabel),
                    style = MaterialTheme.typography.sectionTitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
