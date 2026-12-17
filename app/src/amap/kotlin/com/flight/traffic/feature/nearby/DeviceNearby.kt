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
import com.flight.traffic.feature.settings.SettingsGroupGap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.scale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.withResumed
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
import com.flight.traffic.ui.SecondaryContentPadding
import com.flight.traffic.ui.TrafficHeader
import com.flight.traffic.ui.LoadingPage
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
    var requesting by remember { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        requesting = false
        if (context.canLocate()) model.refresh() else model.denied()
    }
    fun locate() {
        if (context.canLocate()) model.refresh()
        else {
            requesting = true
            permissions.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
        }
    }
    LaunchedEffect(lifecycle) {
        if (supported && BuildConfig.HAS_MAP_KEY) lifecycle.withResumed { locate() }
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
    if (supported && BuildConfig.HAS_MAP_KEY) {
        NearbyContent(state, onBack, requesting, ::locate)
    } else {
        Column(Modifier.fillMaxSize()) {
            TrafficHeader(stringResource(R.string.nearby), onBack)
            Text(
                if (!supported) "设备不支持定位，可返回出行页按站名查询。" else "未配置高德 Android Key",
                Modifier.padding(SecondaryContentPadding),
            )
        }
    }
}

@Composable
internal fun NearbyActions(
    locating: Boolean,
    mapAvailable: Boolean,
    expanded: Boolean,
    locate: () -> Unit,
    toggleMap: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val diameter = 40.dp
    // Match the back chevron's 16-unit ink height within each 24-unit viewport.
    val iconHeight = 16f
    Surface(
        modifier = Modifier.padding(end = 8.dp).size(diameter * 2, diameter).testTag("nearbyActions"),
        shape = CircleShape,
        color = colors.surface,
        contentColor = colors.onSurface,
    ) {
        Row {
            IconButton(
                onClick = locate,
                enabled = !locating,
                modifier = Modifier.size(diameter),
                colors = IconButtonDefaults.iconButtonColors(disabledContentColor = colors.onSurface),
            ) {
                Icon(
                    painterResource(if (locating) R.drawable.ic_pin_filled else R.drawable.ic_pin),
                    contentDescription = if (locating) "正在定位" else "重新定位",
                    modifier = Modifier.scale(iconHeight / 21.8f),
                )
            }
            IconButton(onClick = toggleMap, enabled = mapAvailable, modifier = Modifier.size(diameter)) {
                Icon(
                    painterResource(if (expanded) R.drawable.ic_map_filled else R.drawable.ic_map),
                    contentDescription = if (expanded) "收起地图" else "附近地图",
                    modifier = Modifier.scale(iconHeight / (if (expanded) 19.16f else 19.8f)),
                )
            }
        }
    }
}

@Composable
internal fun NearbyContent(
    state: NearbyStatus,
    onBack: () -> Unit,
    requesting: Boolean = false,
    locate: () -> Unit,
) {
    val context = LocalContext.current
    var map by remember(state) { mutableStateOf(false) }
    val loading = requesting || state == NearbyStatus.Loading
    LoadingPage(loading, header = {
        TrafficHeader(stringResource(R.string.nearby), onBack) {
            NearbyActions(
                locating = loading,
                mapAvailable = state is NearbyStatus.Ready,
                expanded = map,
                locate = locate,
                toggleMap = { map = !map },
            )
        }
    }) {
        when (val status = state) {
            is NearbyStatus.Ready -> key(status) { NearbyResults(status, map) { map = true } }
            else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(SecondaryContentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (status) {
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
}

@Composable
private fun NearbyResults(data: NearbyStatus.Ready, map: Boolean, showMap: () -> Unit) {
    val app = LocalContext.current.applicationContext as FLightTrafficApplication
    val search = viewModel(key = "nearbyStation") { LineViewModel(AmapLineSearch(app), app.transitRepository, SearchMode.STOP) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var selected by remember { mutableIntStateOf(-1) }
    if (map) Box(Modifier.fillMaxWidth().fillMaxHeight(0.44f)) {
        NearbyMap(data, selected) { index ->
            selected = index
            scope.launch { list.scrollToItem(index) }
        }
    }
    if (data.stops.isEmpty()) Text("该范围内未检索到珠海公交站点", Modifier.padding(SecondaryContentPadding))
    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
        state = list,
        contentPadding = SecondaryContentPadding,
        verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
    ) {
        itemsIndexed(data.stops) { index, row ->
            NearbyRow(
                row = row,
                selected = selected == index,
                onVerify = {
                    val name = row.stop.name.removeSuffix("(公交站)").removeSuffix("（公交站）").trim()
                    if (name.isNotEmpty()) search.load(name, page = 1)
                },
            ) {
                selected = index
                showMap()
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
