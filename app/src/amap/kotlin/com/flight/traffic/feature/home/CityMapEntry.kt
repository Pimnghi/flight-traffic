package com.flight.traffic.feature.home

import com.flight.traffic.LocalMapStyle
import com.flight.traffic.feature.detail.LocalMapBottomClipPx
import com.flight.traffic.domain.model.MapStyle

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import android.app.Activity
import android.content.ContextWrapper
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Point
import android.view.KeyEvent
import android.view.MotionEvent
import android.os.SystemClock
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.withResumed
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.AMap
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.MapView
import com.amap.api.maps.TextureMapView
import com.amap.api.maps.MapsInitializer
import com.amap.api.maps.model.LatLng
import com.flight.traffic.BuildConfig
import com.flight.traffic.core.location.canLocate
import com.flight.traffic.core.location.supportsLocation
import com.flight.traffic.data.remote.amap.AmapNearby
import com.flight.traffic.feature.detail.DetailPage
import com.flight.traffic.feature.nearby.RelocateButton
import com.flight.traffic.ui.TrafficHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private fun defaultCamera() = CameraPosition(LatLng(22.271, 113.577), 12f, 0f, 0f)

private enum class LocationRequest { Automatic, Manual }

@Composable
internal fun CityMapEntry(close: () -> Unit) {
    val camera = rememberSaveable { mutableStateOf(defaultCamera()) }
    val app = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var map by remember(lifecycle) { mutableStateOf<AMap?>(null) }
    var initial by rememberSaveable { mutableStateOf(true) }
    var request by remember { mutableStateOf<LocationRequest?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (app.canLocate()) request = LocationRequest.Manual
        else Toast.makeText(app, "未授权定位，仍可浏览地图", Toast.LENGTH_SHORT).show()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { request = null }
    LaunchedEffect(map, request) {
        val target = map ?: return@LaunchedEffect
        val action = request ?: return@LaunchedEffect
        lifecycle.withResumed { }
        val point = try {
            AmapNearby(app).cityMapCenter()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } catch (_: LinkageError) {
            null
        }
        ensureActive()
        if (request != action || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@LaunchedEffect
        request = null
        val position = if (point != null && app.canLocate()) {
            CameraPosition(LatLng(point.latitude, point.longitude), 16f, 0f, 0f)
        } else {
            if (action == LocationRequest.Automatic) return@LaunchedEffect
            Toast.makeText(app, "未能确认当前位置在珠海市内，已显示珠海市", Toast.LENGTH_SHORT).show()
            defaultCamera()
        }
        target.animateCamera(CameraUpdateFactory.newCameraPosition(position))
    }
    val entered = mapPageEntered()
    DetailPage(
        header = { TrafficHeader("地图", close) },
        mapLabel = "",
        showActionBackdrop = false,
        startAction = if (map == null) null else ({
            RelocateButton(request != null) {
                when {
                    !app.supportsLocation() -> Toast.makeText(app, "设备不支持定位", Toast.LENGTH_SHORT).show()
                    app.canLocate() -> request = LocationRequest.Manual
                    else -> permission.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
                }
            }
        }),
    ) {
        when {
            !BuildConfig.HAS_MAP_KEY -> Text(
                "当前版本未配置高德 Android Key，无法打开地图。", Modifier.padding(16.dp),
            )
            !entered -> MapLoading()
            else -> {
                var attempt by remember { mutableIntStateOf(0) }
                // A late automatic fix must not undo a user's pan or zoom.
                Box(Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val type = awaitPointerEvent(PointerEventPass.Initial).type
                            if (type != PointerEventType.Press && type != PointerEventType.Scroll) continue
                            if (request == LocationRequest.Automatic) request = null
                        }
                    }
                }) {
                    key(attempt) {
                        CityMap(camera, onReady = { ready ->
                            map = ready
                            if (initial && app.canLocate() && app.supportsLocation()) {
                                request = LocationRequest.Automatic
                            }
                            initial = false
                        }) { attempt++ }
                    }
                }
            }
        }
    }
}

@Composable
internal fun mapPageEntered(): Boolean {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var entered by remember(lifecycle) { mutableStateOf(false) }
    // Wait for navigation to finish sliding in before attaching the native map.
    LaunchedEffect(lifecycle) { lifecycle.withResumed { entered = true } }
    return entered
}

@Composable
internal fun MapLoading() {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    }
}

@Composable
internal fun CityMap(
    camera: MutableState<CameraPosition>,
    inSheet: Boolean = false,
    stationTarget: LatLng? = null,
    stationRequest: Any? = null,
    onReady: (AMap) -> Unit = {},
    retry: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var loaded by remember(context, lifecycle) { mutableStateOf(false) }
    var failed by remember(context, lifecycle) { mutableStateOf(false) }
    if (failed) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("地图未加载，请检查网络、密钥和签名配置。")
                TextButton(onClick = retry) { Text("重新加载") }
            }
        }
        return
    }
    val style = LocalMapStyle.current
    val host = LocalView.current
    val window = remember(host) {
        (host.parent as? DialogWindowProvider)?.window
            ?: generateSequence(host.context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>().firstOrNull()?.window
    }
    val display = host.display
    val refreshRate = remember(display, display?.mode) {
        display?.let { screen ->
            val current = screen.mode
            screen.supportedModes.filter {
                it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
            }.maxOfOrNull { it.refreshRate }
        }
    }
    val ready by rememberUpdatedState(onReady)
    var view by remember(context, lifecycle) { mutableStateOf<android.view.View?>(null) }
    var renderer by remember(context, lifecycle) { mutableStateOf<AMap?>(null) }
    val logoMargin = LocalMapBottomClipPx.current + with(LocalDensity.current) { 24.dp.roundToPx() }
    LaunchedEffect(renderer, logoMargin) {
        renderer?.uiSettings?.setLogoBottomMargin(logoMargin)
    }
    // Keep the map session and camera intact when the display mode changes.
    DisposableEffect(window, renderer, refreshRate) {
        val map = renderer
        val previous = window?.attributes?.preferredRefreshRate
        val highRefresh = map != null && refreshRate != null && refreshRate.roundToInt() > 60
        if (map != null && refreshRate != null && refreshRate > 0f) {
            map.setRenderFps(refreshRate.roundToInt())
            if (highRefresh && window != null) {
                window.attributes = window.attributes.apply { preferredRefreshRate = refreshRate }
            }
        }
        onDispose {
            if (highRefresh && window != null && previous != null &&
                window.attributes.preferredRefreshRate == refreshRate
            ) {
                window.attributes = window.attributes.apply { preferredRefreshRate = previous }
            }
        }
    }
    DisposableEffect(context, lifecycle) {
        var session: MapSession? = null
        try {
            MapsInitializer.updatePrivacyShow(context.applicationContext, true, true)
            MapsInitializer.updatePrivacyAgree(context.applicationContext, true)
            // A separate SurfaceView cannot be sampled by the sheet's Compose blur layer.
            val mapView: android.view.View
            val owner: MapSession
            val map: AMap
            if (inSheet && android.os.Build.VERSION.SDK_INT >= 31) {
                val texture = TextureMapView(context)
                mapView = texture
                owner = MapSession(texture::onResume, texture::onPause, texture::onDestroy)
                session = owner
                texture.onCreate(null)
                map = checkNotNull(texture.map)
            } else {
                val surface = MapView(context)
                mapView = surface
                owner = MapSession(surface::onResume, surface::onPause, surface::onDestroy)
                session = owner
                surface.onCreate(null)
                map = checkNotNull(surface.map)
            }
            map.mapType = when (style) {
                MapStyle.NORMAL -> AMap.MAP_TYPE_NORMAL
                MapStyle.SATELLITE -> AMap.MAP_TYPE_SATELLITE
                MapStyle.NIGHT -> AMap.MAP_TYPE_NIGHT
                MapStyle.NAVI -> AMap.MAP_TYPE_NAVI
                MapStyle.BUS -> AMap.MAP_TYPE_BUS
                MapStyle.NAVI_NIGHT -> AMap.MAP_TYPE_NAVI_NIGHT
            }
            map.uiSettings.setZoomControlsEnabled(false)
            map.setOnMapLoadedListener {
                if (!owner.closed && !failed && !loaded) {
                    ready(map)
                    loaded = true
                }
            }
            map.moveCamera(
                if (stationTarget != null) CameraUpdateFactory.newLatLngZoom(stationTarget, map.maxZoomLevel)
                else CameraUpdateFactory.newCameraPosition(camera.value)
            )
            map.setOnCameraChangeListener(object : AMap.OnCameraChangeListener {
                override fun onCameraChange(position: CameraPosition) = Unit
                override fun onCameraChangeFinish(position: CameraPosition) {
                    if (!owner.closed && !failed) camera.value = position
                }
            })
            lifecycle.addObserver(owner)
            renderer = map
            view = mapView
        } catch (_: Exception) {
            failed = true
        } catch (_: LinkageError) {
            failed = true
        }
        onDispose {
            session?.let {
                lifecycle.removeObserver(it)
                it.close()
            }
        }
    }
    LaunchedEffect(context, lifecycle, loaded) {
        if (!loaded) {
            delay(20_000)
            failed = true
        }
    }
    val readyTag = if (loaded && inSheet) Modifier.testTag("sheetMapReady") else Modifier
    val keyboard = remember { FocusRequester() }
    LaunchedEffect(loaded) {
        if (loaded) keyboard.requestFocus()
    }
    val zoom = if (loaded) {
        Modifier.focusRequester(keyboard).onPreviewKeyEvent { event ->
            val key = event.nativeKeyEvent
            if (key.isCtrlPressed || key.isAltPressed || key.isMetaPressed) return@onPreviewKeyEvent false
            val delta = when (key.keyCode) {
                KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_ADD -> 1f
                KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> -1f
                else -> return@onPreviewKeyEvent false
            }
            if (key.action == KeyEvent.ACTION_DOWN) renderer?.moveCamera(CameraUpdateFactory.zoomBy(delta))
            true
        }.focusable().mapWheelZoom { delta, focus ->
            renderer?.moveCamera(CameraUpdateFactory.zoomBy(delta, focus))
        }
    } else Modifier
    val stationInput = stationTarget?.let { key(stationRequest) { stationTap(view, renderer, loaded, it) } } ?: Modifier
    Box(Modifier.fillMaxSize().then(readyTag).then(zoom).then(stationInput), contentAlignment = Alignment.Center) {
        view?.let { mapView ->
            key(mapView) { AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize()) }
        }
        if (!loaded) MapLoading()
    }
}

@Composable
private fun stationTap(
    view: android.view.View?,
    renderer: AMap?,
    loaded: Boolean,
    stationTarget: LatLng,
): Modifier {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var interacted by remember(view) { mutableStateOf(false) }
    LaunchedEffect(view, loaded, stationTarget, interacted) {
        val targetView = view ?: return@LaunchedEffect
        val map = renderer ?: return@LaunchedEffect
        if (!loaded || interacted) return@LaunchedEffect
        // A different nearby stop can be selected without recreating the map.
        val current = map.cameraPosition
        val maxZoom = map.maxZoomLevel
        if (current.target != stationTarget || current.zoom != maxZoom) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(stationTarget, maxZoom))
        }
        // Allow native POI labels to settle after the first map frame.
        delay(350)
        if (interacted || !targetView.isShown || !targetView.hasWindowFocus() ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
        val pixel = map.projection.toScreenLocation(stationTarget) ?: return@LaunchedEffect
        if (kotlin.math.abs(pixel.x - targetView.width / 2) > 2 ||
            kotlin.math.abs(pixel.y - targetView.height / 2) > 2) return@LaunchedEffect
        val time = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(time, SystemClock.uptimeMillis(), action,
                pixel.x.toFloat(), pixel.y.toFloat(), 0)
            try {
                event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                targetView.dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
    }
    return Modifier.pointerInput(view) {
        awaitPointerEventScope {
            while (true) {
                val type = awaitPointerEvent(PointerEventPass.Initial).type
                if (type == PointerEventType.Press || type == PointerEventType.Scroll) {
                    interacted = true
                    break
                }
            }
        }
    }
}

// Observe without consuming: AndroidView shares its dispatch state with touch input.
internal fun Modifier.mapWheelZoom(onZoom: (Float, Point) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            if (event.type != PointerEventType.Scroll) continue
            val change = event.changes.firstOrNull { !it.isConsumed && it.scrollDelta.y != 0f } ?: continue
            val point = Point(change.position.x.roundToInt(), change.position.y.roundToInt())
            onZoom((-change.scrollDelta.y * 0.5f).coerceIn(-2f, 2f), point)
        }
    }
}
