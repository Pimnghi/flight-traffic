package com.flight.traffic.feature.home

import com.flight.traffic.feature.detail.DetailActions
import com.flight.traffic.feature.detail.StopNodeRow
import com.flight.traffic.ui.DirectionText
import com.flight.traffic.ui.SecondaryContentPadding
import com.flight.traffic.ui.TrafficHeader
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
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.semantics.contentDescription
import com.flight.traffic.feature.settings.CardNote
import com.flight.traffic.feature.settings.SettingValueRow
import com.flight.traffic.feature.settings.SettingsChevron
import com.flight.traffic.feature.settings.SettingsGroupGap
import com.flight.traffic.feature.settings.SettingsTextInset
import com.flight.traffic.ui.theme.sectionTitle
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flight.traffic.ui.LoadingPage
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
internal fun OnlineDetail(selected: SelectedLine, model: LineViewModel, fromStation: Boolean, dismiss: () -> Unit) {
    val favorites = LocalOnlineFavorites.current
    val saved = favorites?.state?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(selected.cached, selected.route) {
        if (selected.cached && !selected.offline) favorites?.reload()
    }
    val routeKey = selected.route.key
    val reverse = selected.reverse?.key
    val exists = saved != null && (routeKey in saved || (reverse != null && reverse in saved))
    // Upgrade a single-direction favorite when the SDK first confirms its opposite.
    LaunchedEffect(routeKey, reverse, saved) {
        if (reverse != null && saved != null && !saved.busy && !saved.failed && exists &&
            (routeKey !in saved || reverse !in saved)
        ) {
            val owner = if (routeKey in saved) routeKey else reverse
            favorites?.setFavorite(owner, true, if (owner == routeKey) reverse else routeKey)
        }
    }
    var showMap by rememberSaveable { mutableStateOf(false) }
    var consent by remember { mutableStateOf(false) }
    LoadingPage(selected.data == null && selected.error == null, header = {
        TrafficHeader(
            stringResource(R.string.line_detail), dismiss,
            if (fromStation) "返回站点" else if (model.direct) "返回" else "返回线路",
        ) {
            DetailActions(
                saved = exists,
                favoriteEnabled = (exists || selected.cached) && saved?.busy == false,
                reload = saved?.failed == true,
                onFavorite = {
                    if (saved?.failed == true) favorites?.reload()
                    else favorites?.setFavorite(routeKey, !exists, reverse)
                },
                onSwitch = selected.reverse?.let { reverse -> { model.select(reverse) } },
                mapLabel = "查看线路地图",
                mapVisible = showMap,
                onMap = if (selected.data == null) null else ({
                    if (showMap) showMap = false else consent = true
                }),
            )
        }
    }) {
        if (selected.error != null) {
            Text(if (model.local && selected.offline && selected.data == null) "无法读取本地线路" else selected.error.description() +
                if (selected.offline) " · 当前显示本地缓存" else "")
            TextButton(onClick = { model.select(selected.route) }) { Text("重试") }
        }
        selected.data?.let { data ->
            if (!selected.cached) Text("本地缓存写入失败，暂时无法收藏")
            key(data.detail.route.key, data.detail.route.updatedAt) { LineBody(data, showMap, model::fromLine) }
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
    LazyColumn(
        Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("routeList"),
        state = list,
        contentPadding = SecondaryContentPadding,
    ) {
        // Keep the summary in one item so map marker i scrolls to list item i + 1.
        item {
            Column(Modifier.padding(bottom = SettingsGroupGap)) {
                Text(
                    route.name.routeDisplayName(), Modifier.testTag("detailName").padding(horizontal = SettingsTextInset),
                    style = MaterialTheme.typography.sectionTitle,
                    fontSize = 24.sp,
                    lineHeight = 32.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                RouteNotes(data.detail)
                Spacer(Modifier.height(8.dp))
                RouteInfoCard(
                    R.string.origin, route.origin,
                    R.string.destination, route.destination,
                    Modifier.testTag("detailDirection").semantics(mergeDescendants = true) {},
                )
                Spacer(Modifier.height(SettingsGroupGap))
                RouteInfoCard(R.string.first_bus, route.firstLabel, R.string.last_bus, route.lastLabel)
                Spacer(Modifier.height(SettingsGroupGap))
                RouteInfoCard(R.string.fare, route.fareLabel)
                if (showMap && data.path.size < 2) CardNote("暂无轨迹，仅展示可用站点")
            }
        }
        itemsIndexed(stops) { index, stop ->
            val openLabel = stringResource(R.string.station_details)
            Surface(
                shape = detailRowShape(index, stops.lastIndex),
                color = if (selected == index) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().testTag("stop-$index")
                    .semantics { this.selected = selected == index }
                    .clickable { if (showMap) selected = index else onStation(stop) },
            ) {
                StopNodeRow(index, stops.lastIndex, insets = PaddingValues(start = SettingsTextInset, end = 4.dp)) {
                    Text(
                        stop.name + if (showMap && stop.latitude == null) " · 暂无坐标" else "",
                        Modifier.weight(1f).padding(vertical = 10.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    IconButton(
                        onClick = { onStation(stop) },
                        modifier = Modifier.testTag("openStop-$index")
                            .semantics { contentDescription = "${stop.name}，$openLabel" },
                    ) { SettingsChevron() }
                }
            }
        }
        item {
            Box(Modifier.testTag("stopCount").semantics(mergeDescendants = true) {}) {
                CardNote(stringResource(R.string.route_stop_count, stops.size))
            }
        }
    }
}

@Composable
internal fun detailRowShape(index: Int, lastIndex: Int): androidx.compose.foundation.shape.CornerBasedShape {
    val corners = MaterialTheme.shapes.large
    val square = CornerSize(0.dp)
    return corners.copy(
        topStart = if (index == 0) corners.topStart else square,
        topEnd = if (index == 0) corners.topEnd else square,
        bottomStart = if (index == lastIndex) corners.bottomStart else square,
        bottomEnd = if (index == lastIndex) corners.bottomEnd else square,
    )
}

@Composable
private fun RouteInfoCard(
    label: Int,
    value: String?,
    secondLabel: Int? = null,
    secondValue: String? = null,
    modifier: Modifier = Modifier,
) {
    val unknown = stringResource(R.string.unknown_value)
    Surface(shape = MaterialTheme.shapes.large, modifier = modifier) {
        Column {
            SettingValueRow(stringResource(label), value?.takeIf { it.isNotBlank() } ?: unknown)
            if (secondLabel != null) {
                HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                SettingValueRow(stringResource(secondLabel), secondValue?.takeIf { it.isNotBlank() } ?: unknown)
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
                DirectionText(label, Modifier.testTag("routeMapLoaded").padding(6.dp),
                    maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
