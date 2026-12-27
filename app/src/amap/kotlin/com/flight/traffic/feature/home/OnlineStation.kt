package com.flight.traffic.feature.home

import androidx.compose.ui.platform.LocalContext
import com.flight.traffic.domain.model.routeDisplayName
import com.flight.traffic.domain.model.routeOptions
import com.flight.traffic.feature.detail.DetailFavorite
import com.flight.traffic.feature.detail.MapSheetLayout
import com.flight.traffic.feature.detail.aboveMap
import com.flight.traffic.ui.TrafficHeader
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.flight.traffic.ui.SecondaryLazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import com.flight.traffic.feature.settings.CardNote
import com.flight.traffic.feature.settings.SettingsChevron
import com.flight.traffic.feature.settings.SettingsGroupGap
import com.flight.traffic.feature.settings.SettingsIconSize
import com.flight.traffic.feature.settings.SettingsTextInset
import com.flight.traffic.feature.detail.StationSummaryCard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.flight.traffic.R
import androidx.compose.ui.res.stringResource
import com.flight.traffic.ui.DirectionText
import com.flight.traffic.ui.TransitCard
import com.flight.traffic.ui.StationAddressState
import com.flight.traffic.domain.repository.GeoPoint
import androidx.compose.ui.Modifier
import com.flight.traffic.ui.cardRow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.flight.traffic.feature.detail.DetailPage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.MarkerOptions
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.repository.StationInfo
import com.flight.traffic.feature.navigation.LocalOnlineFavorites

@Composable
internal fun StationRow(
    info: StationInfo, duplicate: Boolean, addresses: StationAddressState?, center: GeoPoint?, open: () -> Unit,
) {
    TransitCard(
        name = info.stop.name,
        route = false,
        station = info.stop,
        addresses = addresses,
        center = center,
        note = if (duplicate) stringResource(R.string.duplicate_station, info.stop.key.id) else null,
        onClick = open,
    )
}

@Composable
internal fun OnlineStation(
    state: SelectedStation,
    model: LineViewModel,
    scroll: LazyListState,
    addresses: StationAddressState?,
    dismiss: () -> Unit,
) {
    val stop = state.info.stop
    val favorites = LocalOnlineFavorites.current
    val saved = favorites?.state?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(state.refreshed, stop.updatedAt) {
        if (state.refreshed && state.cached) favorites?.reload()
    }
    val mappable = stop.latitude != null && stop.longitude != null
    MapSheetLayout(mappable, dismiss, { CachedStationMap(stop) }) { openMap, back, headerModifier, sheetHeight ->
        DetailPage(
            loading = state.loading,
            mapLabel = "查看站点地图",
            onMap = if (mappable) openMap else null,
            header = {
                Box(headerModifier) {
                    TrafficHeader(stringResource(R.string.station_detail), back) {
                        val exists = saved != null && stop.key in saved
                        DetailFavorite(
                            saved = exists,
                            favoriteEnabled = state.cached && saved?.busy == false,
                            reload = saved?.failed == true,
                            onFavorite = {
                                if (saved?.failed == true) favorites?.reload()
                                else favorites?.setFavorite(stop.key, !exists)
                            },
                        )
                    }
                }
            },
        ) { padding ->
            val listPadding = padding.aboveMap(sheetHeight)
            val routes = remember(state.info.routes) { state.info.routes.routeOptions() }
            SecondaryLazyColumn(
                Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("stationList"),
                state = scroll,
                contentPadding = listPadding,
            ) {
                item {
                    StationSummaryCard(stop, addresses)
                    if (!state.cached) {
                        CardNote(stringResource(
                            if (model.local && !state.refreshed) R.string.station_read_failed else R.string.station_save_failed,
                        ))
                    }
                    if (state.incomplete) CardNote("未能获取最新站点信息，当前数据可能不完整")
                    if (routes.isNotEmpty()) Spacer(Modifier.height(SettingsGroupGap))
                }
                itemsIndexed(routes) { index, option ->
                    val route = option.route
                    Surface(shape = detailRowShape(index, routes.lastIndex)) {
                        Column {
                            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                            Row(
                                Modifier.fillMaxWidth().testTag("stationLine").clickable { model.select(route) }
                                    .cardRow(twoLines = route.origin != null && route.destination != null),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(painterResource(R.drawable.ic_bus), null, Modifier.size(SettingsIconSize),
                                    tint = MaterialTheme.colorScheme.primary)
                                Column(Modifier.weight(1f)) {
                                    Text(route.name.routeDisplayName(), style = MaterialTheme.typography.titleMedium)
                                    if (route.origin != null && route.destination != null) {
                                        DirectionText(
                                            option.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                SettingsChevron()
                            }
                        }
                    }
                }
                item {
                    Box(Modifier.testTag("stationLines").semantics(mergeDescendants = true) {}) {
                        CardNote("途径 ${routes.size} 条线路")
                    }
                }
            }
        }
    }
}

@Composable
internal fun CachedStationMap(stop: BusStop) {
    val latitude = stop.latitude ?: return
    StationMap(stop.name, LatLng(latitude, stop.longitude ?: return))
}

@Composable
private fun StationMap(name: String, point: LatLng) {
    var attempt by remember { mutableIntStateOf(0) }
    key(attempt, point) {
        val camera = remember { mutableStateOf(CameraPosition(point, 17f, 0f, 0f)) }
        var ready by remember { mutableStateOf(false) }
        val context = LocalContext.current
        CityMap(camera, inSheet = true, onReady = { map ->
            val stopIcon = stopMarkerIcon(context)
            map.addMarker(MarkerOptions().icon(stopIcon).position(point).title(name))?.let {
                it.showInfoWindow()
                ready = true
            }
        }) { attempt++ }
        if (ready) Surface(Modifier.padding(top = 48.dp, start = 8.dp, end = 8.dp), shape = MaterialTheme.shapes.small) {
            Text(name, Modifier.testTag("stationMapReady").padding(6.dp))
        }
    }
}
