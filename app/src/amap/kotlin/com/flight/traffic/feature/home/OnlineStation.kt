package com.flight.traffic.feature.home

import com.flight.traffic.domain.model.routeDisplayName
import com.flight.traffic.feature.detail.DetailActions
import com.flight.traffic.ui.SecondaryContentPadding
import com.flight.traffic.ui.TrafficHeader
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import com.flight.traffic.feature.settings.CardNote
import com.flight.traffic.feature.settings.SettingValueRow
import com.flight.traffic.feature.settings.SettingsChevron
import com.flight.traffic.feature.settings.SettingsGroupGap
import com.flight.traffic.feature.settings.SettingsIconSize
import com.flight.traffic.feature.settings.SettingsNoteGap
import com.flight.traffic.feature.settings.SettingsTextInset
import com.flight.traffic.ui.theme.sectionTitle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.flight.traffic.R
import androidx.compose.ui.res.stringResource
import com.flight.traffic.ui.TransitLabel
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.flight.traffic.ui.LoadingPage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.MarkerOptions
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.repository.StationInfo
import com.flight.traffic.feature.navigation.LocalOnlineFavorites
import java.util.Locale

private fun BusStop.locationLabel(): String =
    if (latitude == null) "暂无坐标 · 站点编号 ${key.id}"
    else String.format(Locale.ROOT, "北纬 %.5f · 东经 %.5f", latitude, longitude)

@Composable
internal fun StationRow(info: StationInfo, duplicate: Boolean, open: () -> Unit) {
    HorizontalDivider()
    TransitLabel(
        R.drawable.ic_pin, info.stop.name,
        Modifier.fillMaxWidth().testTag("stationRow").clickable(onClick = open).padding(vertical = 10.dp),
    ) {
        if (duplicate && info.stop.latitude != null) Text(stringResource(R.string.duplicate_station, info.stop.key.id))
        Text(info.stop.locationLabel(), style = MaterialTheme.typography.bodySmall)
        if (info.routes.isNotEmpty()) {
            Text("途经 ${info.routes.size} 条 · " + info.routes.map { it.name.routeDisplayName() }.distinct().joinToString("、", limit = 3, truncated = "…"),
                color = MaterialTheme.colorScheme.primary, maxLines = 3)
        }
    }
}

@Composable
internal fun OnlineStation(
    state: SelectedStation,
    model: LineViewModel,
    scroll: LazyListState,
    dismiss: () -> Unit,
) {
    val stop = state.info.stop
    val favorites = LocalOnlineFavorites.current
    val saved = favorites?.state?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(state.refreshed, stop.updatedAt) {
        if (state.refreshed && state.cached) favorites?.reload()
    }
    var consent by remember { mutableStateOf(false) }
    var showMap by rememberSaveable(stop.key.id) { mutableStateOf(false) }
    LoadingPage(state.loading, header = {
        TrafficHeader(stringResource(R.string.station_detail), dismiss) {
            val exists = saved != null && stop.key in saved
            DetailActions(
                saved = exists,
                favoriteEnabled = state.cached && saved?.busy == false,
                reload = saved?.failed == true,
                onFavorite = {
                    if (saved?.failed == true) favorites?.reload()
                    else favorites?.setFavorite(stop.key, !exists)
                },
                mapLabel = "查看站点地图",
                mapVisible = showMap,
                onMap = if (stop.latitude == null) null else ({
                    if (showMap) showMap = false else consent = true
                }),
            )
        }
    }) {
        val latitude = stop.latitude
        if (showMap && latitude != null) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.42f)) {
                StationMap(stop.name, LatLng(latitude, checkNotNull(stop.longitude)))
            }
        }
        val routes = state.info.routes
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("stationList"),
            state = scroll,
            contentPadding = SecondaryContentPadding,
        ) {
            item {
                Text(
                    stop.name, Modifier.testTag("stationName").padding(horizontal = SettingsTextInset),
                    style = MaterialTheme.typography.sectionTitle,
                    fontSize = 24.sp, lineHeight = 32.sp, color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(SettingsNoteGap))
                Surface(shape = MaterialTheme.shapes.large) {
                    Column(Modifier.testTag("stationLocation").semantics(mergeDescendants = true) {}) {
                        val unknown = stringResource(R.string.unknown_value)
                        SettingValueRow("经度", stop.longitude?.let { String.format(Locale.ROOT, "%.5f", it) } ?: unknown)
                        HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                        SettingValueRow("纬度", latitude?.let { String.format(Locale.ROOT, "%.5f", it) } ?: unknown)
                    }
                }
                if (!state.cached) {
                    CardNote(stringResource(
                        if (model.local && !state.refreshed) R.string.station_read_failed else R.string.station_save_failed,
                    ))
                }
                if (state.incomplete) CardNote("未能获取最新站点信息，当前数据可能不完整")
                if (routes.isNotEmpty()) Spacer(Modifier.height(SettingsGroupGap))
            }
            itemsIndexed(routes) { index, route ->
                Surface(shape = detailRowShape(index, routes.lastIndex)) {
                    Column {
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                        Row(
                            Modifier.fillMaxWidth().testTag("stationLine").clickable { model.select(route) }
                                .padding(horizontal = SettingsTextInset, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(painterResource(R.drawable.ic_bus), null, Modifier.size(SettingsIconSize),
                                tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text(route.name.routeDisplayName(), style = MaterialTheme.typography.titleMedium)
                                if (route.origin != null && route.destination != null) {
                                    Text(
                                        "${route.origin} → ${route.destination}",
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
    if (consent) MapConsent("打开站点地图") { consent = false; showMap = it }
}

@Composable
internal fun CachedStationMap(stop: BusStop, visible: Boolean, request: Boolean, onDecision: (Boolean) -> Unit) {
    val latitude = stop.latitude ?: return
    if (visible) Box(Modifier.fillMaxWidth().height(240.dp)) {
        StationMap(stop.name, LatLng(latitude, checkNotNull(stop.longitude)))
    }
    if (request) MapConsent("打开站点地图", onDecision)
}

@Composable
private fun StationMap(name: String, point: LatLng) {
    var attempt by remember { mutableIntStateOf(0) }
    key(attempt, point) {
        val camera = remember { mutableStateOf(CameraPosition(point, 17f, 0f, 0f)) }
        var ready by remember { mutableStateOf(false) }
        CityMap(camera, onReady = { map ->
            map.addMarker(MarkerOptions().position(point).title(name))?.let {
                it.showInfoWindow()
                ready = true
            }
        }) { attempt++ }
        if (ready) Surface(Modifier.padding(8.dp), shape = MaterialTheme.shapes.small) {
            Text(name, Modifier.testTag("stationMapReady").padding(6.dp))
        }
    }
}
