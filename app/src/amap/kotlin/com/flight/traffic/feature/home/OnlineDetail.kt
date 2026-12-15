package com.flight.traffic.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.flight.traffic.R
import com.flight.traffic.feature.detail.RouteNotes
import com.flight.traffic.feature.detail.RouteSchedule
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.*
import com.flight.traffic.data.local.datastore.SettingsRepository
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.LineGeometry
import com.flight.traffic.feature.navigation.LocalOnlineFavorites
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@Composable
internal fun OnlineDetail(selected: SelectedLine, model: LineViewModel) {
    val favorites = LocalOnlineFavorites.current
    val saved = favorites?.state?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(selected.cached, selected.route) {
        if (selected.cached && !model.local && !selected.offline) favorites?.reload()
    }
    var showMap by rememberSaveable { mutableStateOf(false) }
    var consent by remember { mutableStateOf(false) }
    val station by model.station.collectAsStateWithLifecycle()
    Dialog(onDismissRequest = model::back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = model::back) {
                        Text(if (station != null) "返回站点" else if (model.direct) "返回" else "返回线路")
                    }
                    Text("高德公交", Modifier.weight(1f))
                    if (selected.cached && favorites != null && saved != null) {
                        val exists = selected.route.key in saved
                        TextButton(enabled = !saved.busy, onClick = {
                            if (saved.failed) favorites.reload()
                            else favorites.setFavorite(selected.route.key, !exists)
                        }) { Text(if (saved.failed) "重载收藏" else if (exists) "取消收藏" else "收藏") }
                    }
                }
                if ((model.local || selected.offline) && selected.data != null) {
                    CacheNotice(model, selected.data.detail.route.updatedAt)
                }
                if (selected.error != null) {
                    Text(if (model.local && selected.offline && selected.data == null) "无法读取本地线路" else selected.error.description() +
                        if (selected.offline) " · 当前显示本地缓存" else "")
                    TextButton(onClick = { model.select(selected.route) }) { Text("重试") }
                }
                if (selected.data == null && selected.error == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                selected.data?.let { data ->
                    if (!selected.cached) Text("本地缓存写入失败，暂时无法收藏")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        selected.reverse?.let { reverse ->
                            TextButton(onClick = { model.select(reverse) }) { Text("切换方向") }
                        }
                        TextButton(onClick = {
                            if (showMap) showMap = false else consent = true
                        }) { Text(if (showMap) "收起地图" else "查看线路地图") }
                    }
                    key(data.detail.route.key, data.detail.route.updatedAt) { LineBody(data, showMap, model::fromLine) }
                }
            }
        }
    }
    if (consent) MapConsent("打开线路地图") { consent = false; showMap = it }
}

@Composable
internal fun MapConsent(title: String, onDecision: (Boolean) -> Unit) {
    val uri = LocalUriHandler.current
    var failed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { onDecision(false) },
        title = { Text(title) },
        text = {
            Column {
                Text("高德地图 SDK 将联网加载地图，可能收集设备信息、IP 地址、网络状态和地图浏览区域。无需定位。")
                TextButton(onClick = { failed = runCatching { uri.openUri(POLICY) }.isFailure }) {
                    Text(if (failed) POLICY else "高德地图开放平台隐私权政策")
                }
            }
        },
        confirmButton = { Button(onClick = { onDecision(true) }) { Text("同意并打开") } },
        dismissButton = { TextButton(onClick = { onDecision(false) }) { Text("取消") } },
    )
}

@Composable
private fun LineBody(data: LineGeometry, showMap: Boolean, onStation: (BusStop) -> Unit) {
    val route = data.detail.route
    val stops = data.detail.stops
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    if (showMap) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.46f)) {
            RouteMap(data, selected) { index ->
                selected = index
                scope.launch { list.scrollToItem(index + 1) }
            }
        }
    }
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(16.dp)) {
        item {
            Text(route.name, Modifier.testTag("detailName"), style = MaterialTheme.typography.titleLarge)
            route.number?.let { Text(stringResource(R.string.route_number, it)) }
            Text(route.directionLabel(), Modifier.testTag("detailDirection"))
            RouteNotes(data.detail)
            RouteSchedule(route)
            Text(stringResource(R.string.route_stop_count, stops.size), Modifier.testTag("stopCount"), color = MaterialTheme.colorScheme.primary)
            if (showMap && data.path.size < 2) Text("暂无轨迹，仅展示可用站点")
        }
        itemsIndexed(stops) { index, stop ->
            Surface(
                color = if (selected == index) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().testTag("stop-$index")
                    .semantics { this.selected = selected == index }
                    .clickable { selected = index },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val endpoint = when (index) {
                        0 -> " · 起点"
                        stops.lastIndex -> " · 终点"
                        else -> ""
                    }
                    Text("${index + 1}   ${stop.name}$endpoint" + if (showMap && stop.latitude == null) " · 暂无坐标" else "",
                        Modifier.weight(1f).padding(14.dp))
                    TextButton(onClick = { onStation(stop) }, modifier = Modifier.testTag("openStop-$index")) {
                        Text(stringResource(R.string.station_details))
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteMap(data: LineGeometry, selected: Int, onSelect: (Int) -> Unit) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context).settings.catch { emit(AppSettings()) } }
    val preferences by settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val path = remember(data) { data.path.map { LatLng(it.latitude, it.longitude) } }
    val stops = remember(data) {
        data.detail.stops.map { stop -> stop.latitude?.let { LatLng(it, checkNotNull(stop.longitude)) } }
    }
    val points = remember(data) { path + stops.filterNotNull() }
    if (points.isEmpty()) {
        Text("暂无可用地图坐标")
        return
    }
    var attempt by remember { mutableIntStateOf(0) }
    key(attempt, preferences.showMapStops) {
        val camera = remember { mutableStateOf(CameraPosition(points.first(), 13f, 0f, 0f)) }
        var controller by remember { mutableStateOf<com.amap.api.maps.AMap?>(null) }
        val markers = remember { mutableMapOf<Int, Marker>() }
        val select by rememberUpdatedState(onSelect)
        CityMap(camera, onReady = { map ->
            if (path.size >= 2) {
                map.addPolyline(PolylineOptions().addAll(path).width(12f).color(0xFF00796B.toInt()))
            }
            if (preferences.showMapStops) {
                stops.forEachIndexed { index, point ->
                    if (point != null) {
                        val marker = map.addMarker(MarkerOptions().position(point)
                            .title("${index + 1} · ${data.detail.stops[index].name}"))
                        marker.setObject(index)
                        markers[index] = marker
                    }
                }
                map.setOnMarkerClickListener { marker ->
                    (marker.getObject() as? Int)?.let { select(it) }
                    true
                }
            }
            val bounds = LatLngBounds.builder()
            points.forEach { bounds.include(it) }
            map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 64))
            controller = map
        }) { attempt++ }
        LaunchedEffect(selected, controller) {
            val map = controller ?: return@LaunchedEffect
            val point = stops.getOrNull(selected) ?: return@LaunchedEffect
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(point, 16f))
            markers[selected]?.showInfoWindow()
        }
        if (controller != null) {
            Surface(Modifier.padding(8.dp), shape = MaterialTheme.shapes.small) {
                val label = data.detail.stops.getOrNull(selected)?.name ?: data.detail.route.directionLabel()
                Text(label, Modifier.testTag("routeMapLoaded").padding(6.dp),
                    maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
