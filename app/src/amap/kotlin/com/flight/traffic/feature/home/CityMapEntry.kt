package com.flight.traffic.feature.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.AMap
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.MapView
import com.amap.api.maps.MapsInitializer
import com.amap.api.maps.model.LatLng
import com.flight.traffic.BuildConfig
import kotlinx.coroutines.delay

internal const val POLICY = "https://lbs.amap.com/pages/privacy/"

@Composable
internal fun CityMapEntry() {
    var opened by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { opened = true }) { Text("查看珠海地图") }
    if (!opened) return

    val close = { opened = false }
    var agreed by rememberSaveable { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    var linkFailed by remember { mutableStateOf(false) }
    if (!agreed || !BuildConfig.HAS_MAP_KEY) {
        AlertDialog(
            onDismissRequest = close,
            title = { Text("珠海市 · 在线地图") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (BuildConfig.HAS_MAP_KEY) {
                        Text("同意后，高德地图 SDK 将联网加载底图，可能收集设备信息、IP 地址、网络状态和地图浏览区域。本页不申请定位权限，也不显示演示公交数据。拒绝不影响其他功能。")
                        TextButton(onClick = {
                            linkFailed = runCatching { uri.openUri(POLICY) }.isFailure
                        }) { Text("高德地图开放平台隐私权政策") }
                        if (linkFailed) Text("请用浏览器打开 $POLICY")
                    } else {
                        Text("当前版本未配置高德 Android Key，无法打开地图。")
                    }
                }
            },
            confirmButton = {
                if (BuildConfig.HAS_MAP_KEY) {
                    Button(onClick = { agreed = true }) { Text("同意并打开") }
                }
            },
            dismissButton = { TextButton(onClick = close) { Text("返回") } },
        )
        return
    }
    val camera = rememberSaveable { mutableStateOf(CameraPosition(LatLng(22.271, 113.577), 12f, 0f, 0f)) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = close) { Text("返回") }
                    Text("珠海市 · 在线地图", style = MaterialTheme.typography.titleMedium)
                }
                var attempt by remember { mutableIntStateOf(0) }
                key(attempt) { CityMap(camera) { attempt++ } }
            }
        }
    }
}

@Composable
internal fun CityMap(
    camera: MutableState<CameraPosition>,
    onReady: (AMap) -> Unit = {},
    retry: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var loaded by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf<MapView?>(null) }
    DisposableEffect(context, lifecycle) {
        var created: MapView? = null
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> created?.onResume()
                Lifecycle.Event.ON_PAUSE -> created?.onPause()
                else -> Unit
            }
        }
        try {
            MapsInitializer.updatePrivacyShow(context.applicationContext, true, true)
            MapsInitializer.updatePrivacyAgree(context.applicationContext, true)
            val mapView = MapView(context)
            created = mapView
            mapView.onCreate(null)
            val map = checkNotNull(mapView.map)
            map.setOnMapLoadedListener {
                if (created === mapView && !loaded) {
                    onReady(map)
                    loaded = true
                }
            }
            map.moveCamera(CameraUpdateFactory.newCameraPosition(camera.value))
            map.setOnCameraChangeListener(object : AMap.OnCameraChangeListener {
                override fun onCameraChange(position: CameraPosition) = Unit
                override fun onCameraChangeFinish(position: CameraPosition) {
                    camera.value = position
                }
            })
            lifecycle.addObserver(observer)
            view = mapView
        } catch (_: Exception) {
            failed = true
        } catch (_: LinkageError) {
            failed = true
        }
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) created?.onPause()
            created?.onDestroy()
            created = null
        }
    }
    LaunchedEffect(loaded) {
        if (!loaded) {
            delay(20_000)
            failed = true
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        view?.let { mapView -> AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize()) }
        if (!loaded) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (failed) {
                        Text("地图未加载，请检查网络、密钥和签名配置。")
                        TextButton(onClick = retry) { Text("重新加载") }
                    } else {
                        CircularProgressIndicator()
                        Text("正在加载珠海地图…")
                    }
                }
            }
        }
    }
}
