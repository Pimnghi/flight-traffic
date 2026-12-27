package com.flight.traffic.feature.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.flight.traffic.ui.SecondaryLazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import com.flight.traffic.BuildConfig
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.flight.traffic.ui.cardRow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.ui.DirectionText
import com.flight.traffic.ui.TrafficStatus
import com.flight.traffic.ui.TrafficHeader
import com.flight.traffic.domain.model.*
import com.flight.traffic.feature.favorite.FavoriteError
import com.flight.traffic.feature.favorite.FavoriteState

@Composable
internal fun DetailScreen(
    state: DetailState,
    line: Boolean,
    demo: Boolean,
    favorites: FavoriteState,
    onFavorite: (Boolean) -> Unit,
    onReload: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (TransitKey) -> Unit,
    onSwitch: (RouteKey) -> Unit,
) {
    val station = (state as? DetailState.Station)?.stop
    val mappable = BuildConfig.WITH_AMAP && station?.key?.network?.source == "amap" && station.latitude != null
    val reverse = (state as? DetailState.Line)?.run {
        val index = directions.indexOfFirst { it.key == detail.route.key }
        if (index >= 0 && directions.size > 1) directions[(index + 1) % directions.size] else null
    }
    MapSheetLayout(mappable, onBack, mapContent = {
        if (station != null) com.flight.traffic.feature.home.CachedStationMap(station)
    }) { openMap, back, headerModifier, sheetHeight ->
        DetailPage(
            loading = state == DetailState.Loading,
            onSwitch = reverse?.let { route -> { onSwitch(route.key) } },
            mapLabel = "查看站点地图",
            onMap = if (mappable) openMap else null,
            header = {
                Box(headerModifier) {
                    TrafficHeader(
                        title = stringResource(if (line) R.string.line_detail else R.string.station_detail),
                        onBack = back,
                    ) {
                        val key = when (state) {
                            is DetailState.Line -> state.detail.route.key
                            is DetailState.Station -> state.stop.key
                            else -> null
                        }
                        if (key != null) {
                            val saved = key in favorites
                            DetailFavorite(
                                saved = saved,
                                onFavorite = { onFavorite(!saved) },
                                favoriteEnabled = !favorites.busy && !favorites.failed,
                            )
                        }
                    }
                }
            },
        ) { padding ->
            val listPadding = padding.aboveMap(sheetHeight)
            val notices: @Composable () -> Unit = {
                if (favorites.failed) FavoriteError(onReload)
                Text(
                    stringResource(if (demo) R.string.demo_notice else R.string.cache_notice),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                val updatedAt = when (state) {
                    is DetailState.Line -> state.detail.route.updatedAt
                    is DetailState.Station -> state.stop.updatedAt
                    else -> null
                }
                if (!demo && updatedAt != null) {
                    Text(android.text.format.DateFormat.format("yyyy-MM-dd HH:mm", updatedAt).toString())
                    if (CachePolicy.stale(updatedAt)) Text("缓存时间较早或异常，建议联网更新")
                }
            }
            notices()
            SecondaryLazyColumn(
                Modifier.widthIn(max = 600.dp).fillMaxSize(),
                underHeader = false,
                contentPadding = listPadding,
                verticalArrangement = Arrangement.spacedBy(if (line) 0.dp else 8.dp),
            ) {
                when (state) {
                    DetailState.Loading -> Unit
                    DetailState.Missing, DetailState.Failed -> item {
                        TrafficStatus(
                            stringResource(if (state == DetailState.Missing) R.string.missing_detail else R.string.failed_detail),
                            error = state == DetailState.Failed,
                            onRetry = onRetry,
                        )
                    }
                    is DetailState.Line -> lineContent(state, onOpen)
                    is DetailState.Station -> stationContent(state, onOpen)
                }
            }
        }
    }
}

private fun LazyListScope.lineContent(
    state: DetailState.Line,
    onOpen: (TransitKey) -> Unit,
) {
    val route = state.detail.route
    val stops = state.detail.stops
    item {
        RouteSummaryCard(state.detail, route.reverseIn(state.directions))
    }
    item { MapPlaceholder() }
    item { Heading(stringResource(R.string.stops_count, stops.size)) }
    if (stops.isEmpty()) item { Text(stringResource(R.string.no_stops)) }
    itemsIndexed(stops) { index, stop ->
        Surface {
            StopNodeRow(index, stops.lastIndex, Modifier.clickable { onOpen(stop.key) }) {
                Text(stop.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (index == 0 || index == stops.lastIndex) {
                    Text(
                        stringResource(if (index == 0) R.string.origin else R.string.destination),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text("›")
            }
        }
    }
}

private fun LazyListScope.stationContent(state: DetailState.Station, onOpen: (TransitKey) -> Unit) {
    val stop = state.stop
    item {
        StationSummaryCard(stop)
    }
    if (stop.key.network.source == "amap") {
        item { Text("以下仅列出已缓存完整站序的线路") }
    } else item { MapPlaceholder() }
    val options = state.routes.routeOptions()
    item { Heading(stringResource(R.string.routes_count, options.size)) }
    if (options.isEmpty()) item { Text(stringResource(R.string.no_routes)) }
    items(options) { option ->
        val route = option.route
        Surface(onClick = { onOpen(route.key) }, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().cardRow(twoLines = true, horizontal = 16.dp)) {
                Text(route.name.routeDisplayName(), style = MaterialTheme.typography.titleMedium)
                DirectionText(option.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Heading(title: String) {
    Text(title, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun MapPlaceholder() {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.map_pending),
            Modifier.align(Alignment.CenterHorizontally).padding(16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
