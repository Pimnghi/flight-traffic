package com.flight.traffic.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import com.flight.traffic.R
import androidx.compose.ui.res.stringResource
import com.flight.traffic.ui.TransitLabel
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
            Text("途经 ${info.routes.size} 条 · " + info.routes.joinToString("、", limit = 3, truncated = "…") { it.name },
                color = MaterialTheme.colorScheme.primary, maxLines = 3)
        }
    }
}

@Composable
internal fun OnlineStation(state: SelectedStation, model: LineViewModel) {
    val stop = state.info.stop
    val favorites = LocalOnlineFavorites.current
    val saved = favorites?.state?.collectAsStateWithLifecycle()?.value
    var consent by remember { mutableStateOf(false) }
    var showMap by rememberSaveable(stop.key.id) { mutableStateOf(false) }
    Dialog(onDismissRequest = model::leaveStation, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = model::leaveStation) { Text("返回") }
                    Text("高德公交站点", Modifier.weight(1f))
                    if (state.cached && favorites != null && saved != null) {
                        val exists = stop.key in saved
                        TextButton(enabled = !saved.busy, onClick = {
                            if (saved.failed) favorites.reload() else favorites.setFavorite(stop.key, !exists)
                        }) { Text(if (saved.failed) "重载收藏" else if (exists) "取消收藏" else "收藏站点") }
                    }
                }
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                val latitude = stop.latitude
                if (showMap && latitude != null) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight(0.42f)) {
                        StationMap(stop.name, LatLng(latitude, checkNotNull(stop.longitude)))
                    }
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                    item {
                        Text(stop.name, Modifier.testTag("stationName"), style = MaterialTheme.typography.headlineSmall)
                        Text(stop.locationLabel(), Modifier.testTag("stationLocation"))
                        if (model.local && !state.loading) {
                            CacheNotice(model, stop.updatedAt)
                            if (!state.refreshed) Text("仅显示已缓存完整站序的线路")
                        }
                        if (latitude != null) {
                            TextButton(onClick = { if (showMap) showMap = false else consent = true }) {
                                Text(if (showMap) "收起地图" else "查看站点地图")
                            }
                        }
                        if (!state.loading && !state.cached && model.local) {
                            Text(stringResource(R.string.station_read_failed))
                            TextButton(onClick = { model.openStation(state.info) }) { Text(stringResource(R.string.read_again)) }
                        } else {
                            if (!state.loading && !state.cached) Text(stringResource(R.string.station_save_failed))
                            if (state.incomplete) Text("未能匹配该站台，仅显示已知线路")
                        }
                        Text("途经线路 · ${state.info.routes.size}", Modifier.testTag("stationLines"),
                            style = MaterialTheme.typography.titleMedium)
                        if (!state.loading && state.info.routes.isEmpty() && !state.incomplete) {
                            Text(if (model.local && !state.refreshed) "暂无已缓存线路" else "高德暂未提供可用的途经线路")
                        }
                    }
                    items(state.info.routes) { route ->
                        HorizontalDivider()
                        Column(Modifier.fillMaxWidth().testTag("stationLine")
                            .clickable(enabled = !state.loading) { model.select(route) }.padding(vertical = 14.dp)) {
                            Text(route.name, color = MaterialTheme.colorScheme.primary)
                            if (route.origin != null && route.destination != null) {
                                Text("${route.origin} → ${route.destination}")
                            }
                        }
                    }
                }
            }
        }
    }
    if (consent) MapConsent("打开站点地图") { consent = false; showMap = it }
}

@Composable
internal fun CachedStationMap(stop: BusStop) {
    val latitude = stop.latitude ?: return
    var consent by remember { mutableStateOf(false) }
    var show by remember { mutableStateOf(false) }
    Column {
        TextButton(onClick = { if (show) show = false else consent = true }) {
            Text(if (show) "收起地图" else "查看站点地图")
        }
        if (show) Box(Modifier.fillMaxWidth().height(240.dp)) {
            StationMap(stop.name, LatLng(latitude, checkNotNull(stop.longitude)))
        }
    }
    if (consent) MapConsent("打开站点地图") { consent = false; show = it }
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
