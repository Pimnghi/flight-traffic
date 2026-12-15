package com.flight.traffic.feature.nearby

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.*
import androidx.compose.ui.res.stringResource
import com.flight.traffic.R
import com.flight.traffic.BuildConfig
import com.flight.traffic.FLightTrafficApplication
import com.flight.traffic.core.location.canLocate
import com.flight.traffic.core.location.supportsLocation
import com.flight.traffic.data.remote.amap.*
import com.flight.traffic.domain.repository.*
import com.flight.traffic.feature.home.*
import com.flight.traffic.ui.TrafficHeader
import kotlinx.coroutines.launch

internal fun nearbySource(context: Context): NearbySource = AmapNearby(context.applicationContext)

internal fun openLocationSettings(context: Context, permission: Boolean): Boolean {
    val intent = if (permission) {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
    } else Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

@Composable
internal fun DeviceNearby(model: NearbyViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val supported = remember(context) { context.supportsLocation() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by model.state.collectAsStateWithLifecycle()
    var consent by remember { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.canLocate()) model.refresh() else model.denied()
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) model.stop()
            if (event == Lifecycle.Event.ON_RESUME && model.state.value is NearbyStatus.Ready &&
                !context.canLocate()) model.denied()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            model.stop()
        }
    }
    Column(Modifier.fillMaxSize()) {
        TrafficHeader("附近站点", onBack) {
            TextButton(enabled = supported && state != NearbyStatus.Loading && BuildConfig.HAS_MAP_KEY,
                onClick = { consent = true }) {
                Text(if (state is NearbyStatus.Ready) "重新定位" else "定位查站")
            }
        }
        if (!supported) {
            Text("设备不支持定位，可返回首页按站名查询。", Modifier.padding(16.dp))
            return@Column
        }
        if (!BuildConfig.HAS_MAP_KEY) Text("未配置高德 Android Key")
        when (val status = state) {
            is NearbyStatus.Ready -> key(status) { NearbyResults(status) }
            else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("珠海市 · 周边 1 公里", style = MaterialTheme.typography.titleLarge)
                when (status) {
                    NearbyStatus.Idle -> Text("点击「定位查站」获取一次位置。支持大致位置，精确定位可改善距离估算。")
                    is NearbyStatus.SearchError -> Text(status.failure.description())
                    else -> NearbyMessage(status)
                }
                if (status == NearbyStatus.PermissionRequired || status == NearbyStatus.LocationDisabled) {
                    val permission = status == NearbyStatus.PermissionRequired
                    var failed by remember(status) { mutableStateOf(false) }
                    OutlinedButton(onClick = {
                        failed = !openLocationSettings(context, permission)
                    }) { Text(stringResource(R.string.open_location_settings)) }
                    if (failed) {
                        val hint = if (permission) R.string.permission_settings_help else R.string.location_settings_help
                        Text(stringResource(hint), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    if (consent) {
        val uri = LocalUriHandler.current
        var failed by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { consent = false },
            title = { Text("使用一次前台定位") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("仅本次使用系统定位。高德地图和搜索 SDK 将转换坐标、查询周边站点，可能收集位置信息、设备和网络信息。打开地图会联网加载底图。应用不保存定位历史，不在后台持续定位。")
                    TextButton(onClick = { failed = runCatching { uri.openUri(POLICY) }.isFailure }) {
                        Text(if (failed) POLICY else "高德地图开放平台隐私权政策")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    consent = false
                    if (context.canLocate()) model.refresh()
                    else permissions.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
                }) { Text("同意并定位") }
            },
            dismissButton = { TextButton(onClick = { consent = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun NearbyResults(data: NearbyStatus.Ready) {
    val app = LocalContext.current.applicationContext as FLightTrafficApplication
    val search = viewModel(key = "nearbyStation") { LineViewModel(AmapLineSearch(app), app.transitRepository, SearchMode.STOP) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var map by remember { mutableStateOf(false) }
    var selected by remember { mutableIntStateOf(-1) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val label = (if (data.mock) "模拟位置 · " else "") + if (data.approximate) "大致位置" else "本次定位"
            Text(label + (data.accuracy?.let { " · 精度约 ${it} 米" } ?: ""), Modifier.testTag("fixLabel"))
            Text("珠海 · 1 公里内直线距离 · 最多 25 条", style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = { map = !map }) { Text(if (map) "收起地图" else "附近地图") }
    }
    if (map) Box(Modifier.fillMaxWidth().fillMaxHeight(0.44f)) {
        NearbyMap(data, selected) { index ->
            selected = index
            scope.launch { list.scrollToItem(index) }
        }
    }
    if (data.stops.isEmpty()) Text("该范围内未检索到珠海公交站点", Modifier.padding(16.dp))
    LazyColumn(state = list, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(data.stops) { index, row ->
            Surface(shape = MaterialTheme.shapes.medium,
                color = if (selected == index) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                Row(Modifier.fillMaxWidth().clickable { selected = index; map = true }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(row.stop.name, Modifier.testTag("nearbyName"), style = MaterialTheme.typography.titleMedium)
                        Text("约 ${row.meters} 米", Modifier.testTag("nearbyMeters"))
                    }
                    TextButton(onClick = {
                        search.open(row.stop.name.removeSuffix("(公交站)").removeSuffix("（公交站）"))
                    }) { Text("核对站台") }
                }
            }
        }
    }
    OnlineDialogs(search, SearchMode.STOP)
}

@Composable
private fun NearbyMap(data: NearbyStatus.Ready, selected: Int, onSelect: (Int) -> Unit) {
    val center = checkNotNull(data.center).let { LatLng(it.latitude, it.longitude) }
    val points = remember(data) { data.stops.map {
        LatLng(checkNotNull(it.stop.latitude), checkNotNull(it.stop.longitude))
    } }
    var attempt by remember { mutableIntStateOf(0) }
    key(attempt) {
        val camera = remember { mutableStateOf(CameraPosition(center, 15f, 0f, 0f)) }
        var controller by remember { mutableStateOf<com.amap.api.maps.AMap?>(null) }
        val select by rememberUpdatedState(onSelect)
        CityMap(camera, onReady = { amap ->
            amap.addMarker(MarkerOptions().position(center).title("定位参考点")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)))
            val bounds = LatLngBounds.builder().include(center)
            points.forEachIndexed { index, point ->
                bounds.include(point)
                amap.addMarker(MarkerOptions().position(point).title(data.stops[index].stop.name))?.setObject(index)
            }
            amap.setOnMarkerClickListener { marker ->
                (marker.getObject() as? Int)?.let { select(it) }
                false
            }
            if (points.isNotEmpty()) amap.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 56))
            controller = amap
        }) { attempt++ }
        LaunchedEffect(controller, selected) {
            points.getOrNull(selected)?.let { controller?.animateCamera(CameraUpdateFactory.newLatLngZoom(it, 17f)) }
        }
        if (controller != null) Surface(Modifier.padding(8.dp), shape = MaterialTheme.shapes.small) {
            Text(data.stops.getOrNull(selected)?.stop?.name ?: "蓝色标记为定位参考点",
                Modifier.testTag("nearbyMap").padding(6.dp), style = MaterialTheme.typography.labelMedium)
        }
    }
}
