package com.flight.traffic.feature.nearby

import androidx.compose.ui.platform.LocalContext
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.flight.traffic.feature.settings.SettingsGroupGap
import androidx.compose.foundation.layout.*
import com.flight.traffic.ui.SecondaryLazyColumn
import com.flight.traffic.ui.StationAddressState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.flight.traffic.ui.secondaryScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
import com.flight.traffic.feature.detail.MapSheetLayout
import com.flight.traffic.feature.detail.aboveMap
import androidx.compose.foundation.lazy.LazyListState
import com.flight.traffic.ui.TrafficHeader
import com.flight.traffic.feature.detail.DetailPage
import com.flight.traffic.ui.HeaderIconButton
import kotlinx.coroutines.launch

internal fun nearbySource(context: Context): NearbySource = AmapNearby(context.applicationContext)

@Composable
internal fun DeviceNearby(model: NearbyViewModel, onBack: () -> Unit) {
    DeviceLocation(model) { state, requesting, locate ->
        if (state == NearbyStatus.Unavailable) {
            Column(Modifier.fillMaxSize()) {
                TrafficHeader(stringResource(R.string.nearby), onBack)
                Text(
                    if (BuildConfig.HAS_MAP_KEY) "设备不支持定位，可返回首页按站名查询。" else "未配置高德 Android Key",
                    Modifier.padding(SecondaryContentPadding),
                )
            }
        } else {
            NearbyContent(state, onBack, requesting, locate)
        }
    }
}

@Composable
internal fun DeviceLocation(
    model: NearbyViewModel,
    content: @Composable (NearbyStatus, Boolean, () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val supported = remember(context) { context.supportsLocation() }
    if (!supported || !BuildConfig.HAS_MAP_KEY) {
        content(NearbyStatus.Unavailable, false) {}
        return
    }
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
        lifecycle.withResumed { locate() }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) model.stop()
            if (event == Lifecycle.Event.ON_RESUME && context.canLocate()) {
                val current = model.state.value
                if (current == NearbyStatus.PermissionRequired ||
                    (current == NearbyStatus.LocationDisabled &&
                        com.flight.traffic.core.location.ForegroundLocation(context).enabled())
                ) model.refresh()
            }
            if (event == Lifecycle.Event.ON_RESUME && model.state.value is NearbyStatus.Ready &&
                !context.canLocate()) model.denied()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            model.stop()
        }
    }
    content(state, requesting, ::locate)
}

@Composable
internal fun NearbyContent(
    state: NearbyStatus,
    onBack: () -> Unit,
    requesting: Boolean = false,
    locate: () -> Unit,
) {
    val loading = requesting || state == NearbyStatus.Loading
    val data = state as? NearbyStatus.Ready
    val list = key(data) { rememberLazyListState() }
    val scope = rememberCoroutineScope()
    var selected by remember(data) { mutableIntStateOf(-1) }
    var focusRequest by remember(data) { mutableStateOf<StationFocus?>(null) }
    NearbyPage(loading, data != null, locate, onBack, mapContent = {
        if (data != null) key(data) {
            NearbyMap(data, focusRequest) { index ->
                selected = index
                scope.launch { list.scrollToItem(index) }
            }
        }
    }, onOverview = { selected = -1; focusRequest = null }) { listPadding, openMap ->
        when (val status = state) {
            NearbyStatus.LocationDisabled, NearbyStatus.PermissionRequired -> LocationPrompt(status)
            is NearbyStatus.Ready -> key(status) {
                NearbyResults(status, list, selected, listPadding) { index ->
                    selected = index
                    focusRequest = StationFocus(index)
                    openMap()
                }
            }
            else -> Column(Modifier.secondaryScroll().padding(listPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (status) {
                    is NearbyStatus.SearchError -> Text(status.failure.description())
                    else -> NearbyMessage(status)
                }
            }
        }
    }
}

@Composable
internal fun NearbyPage(
    locating: Boolean,
    mapAvailable: Boolean,
    locate: () -> Unit,
    onBack: () -> Unit,
    mapContent: @Composable () -> Unit,
    onOverview: () -> Unit = {},
    content: @Composable ColumnScope.(PaddingValues, () -> Unit) -> Unit,
) {
    val enabled = mapAvailable && !locating
    MapSheetLayout(
        enabled, onBack, mapContent,
        initialWindowFraction = 0.5f,
        mapAlignment = Alignment.CenterVertically,
    ) { openMap, back, headerModifier, height ->
        DetailPage(
            loading = locating,
            startAction = { RelocateButton(locating, locate) },
            mapLabel = "附近地图",
            mapEnabled = enabled,
            onMap = { onOverview(); openMap() },
            header = { Box(headerModifier) { TrafficHeader(stringResource(R.string.nearby), back) } },
        ) { padding -> content(padding.aboveMap(height), openMap) }
    }
}

@Composable
internal fun RelocateButton(locating: Boolean, locate: () -> Unit) {
    HeaderIconButton(
        if (locating) R.drawable.ic_pin_filled else R.drawable.ic_pin,
        if (locating) "正在定位" else "重新定位",
        locate, enabled = !locating,
    )
}

@Composable
private fun NearbyResults(
    data: NearbyStatus.Ready,
    list: LazyListState,
    selected: Int,
    listPadding: PaddingValues,
    showMap: (Int) -> Unit,
) {
    val app = LocalContext.current.applicationContext as FLightTrafficApplication
    val lookup = remember(app) { StationAddresses(app)::lookup }
    val addresses = remember(lookup) { StationAddressState(lookup) }
    val search = viewModel(key = "nearbyStation") { LineViewModel(AmapLineSearch(app), app.transitRepository, SearchMode.STOP) }
    if (data.stops.isEmpty()) Text("该范围内未检索到珠海公交站点", Modifier.padding(SecondaryContentPadding))
    SecondaryLazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
        state = list,
        contentPadding = listPadding,
        verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
    ) {
        itemsIndexed(data.stops) { index, row ->
            NearbyRow(
                row = row,
                selected = selected == index,
                addresses = addresses,
                onVerify = {
                    val name = row.stop.name.removeSuffix("(公交站)").removeSuffix("（公交站）").trim()
                    if (name.isNotEmpty()) search.load(name, page = 1)
                },
            ) {
                showMap(index)
            }
        }
    }
    OnlineDialogs(search, SearchMode.STOP, stationAddress = lookup)
}

private class StationFocus(val index: Int)

@Composable
private fun NearbyMap(data: NearbyStatus.Ready, focusRequest: StationFocus?, onSelect: (Int) -> Unit) {
    val center = checkNotNull(data.center).let { LatLng(it.latitude, it.longitude) }
    val points = remember(data) { data.stops.map {
        LatLng(checkNotNull(it.stop.latitude), checkNotNull(it.stop.longitude))
    } }
    var attempt by remember { mutableIntStateOf(0) }
    key(attempt) {
        val target = focusRequest?.let { points.getOrNull(it.index) }
        val camera = remember { mutableStateOf(CameraPosition(target ?: center, if (target == null) 15f else 18f, 0f, 0f)) }
        var controller by remember { mutableStateOf<com.amap.api.maps.AMap?>(null) }
        val select by rememberUpdatedState(onSelect)
        CityMap(camera, inSheet = true, stationTarget = target, stationRequest = focusRequest, onReady = { amap ->
            amap.setTouchPoiEnable(true)
            amap.addMarker(MarkerOptions().position(center).title("定位参考点")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)))
            amap.setOnPOIClickListener { poi ->
                val index = data.stops.indexOfFirst { it.stop.key.id == poi.poiId }
                if (index >= 0) select(index)
            }
            controller = amap
        }) { attempt++ }
        LaunchedEffect(controller, focusRequest) {
            val map = controller ?: return@LaunchedEffect
            if (target != null) {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(target, 18f))
            } else if (points.isNotEmpty()) {
                val bounds = LatLngBounds.builder().include(center)
                points.forEach { bounds.include(it) }
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 56))
            }
        }
    }
}
