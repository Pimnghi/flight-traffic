package com.flight.traffic.feature.transfer

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.flight.traffic.R
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flight.traffic.BuildConfig
import com.flight.traffic.core.location.canLocate
import com.flight.traffic.core.location.supportsLocation
import com.flight.traffic.data.remote.amap.*
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.feature.settings.SettingsViewModel
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.*
import com.flight.traffic.feature.home.MapConsent
import com.flight.traffic.feature.settings.AmapPolicyLink
import com.flight.traffic.feature.nearby.NearbyMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun OnlineTransfer(catalog: SearchCatalog, settings: SettingsViewModel) {
    val app = LocalContext.current.applicationContext
    if (!BuildConfig.HAS_MAP_KEY) {
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.transfer_title), style = MaterialTheme.typography.titleMedium)
                Text("当前版本未配置高德 Key")
            }
        }
        return
    }
    val preferences by settings.state.collectAsStateWithLifecycle()
    var awaitingConsent by remember { mutableStateOf<(() -> Unit)?>(null) }
    val model = viewModel {
        TransferViewModel(catalog, planner = AmapTransitPlanner(app), online = AmapLineSearch(app))
    }
    var pending by remember { mutableStateOf<TransitPlan?>(null) }
    var visible by remember { mutableStateOf<TransitPlan?>(null) }
    TransferScreen(model, demo = false, request = { action ->
        if (preferences.values.transferConsent) action() else awaitingConsent = action
    }, position = { PositionAction(model) }, routeMap = { plan ->
        if (plan.segments.isEmpty()) Text("高德未返回可用轨迹")
        else OutlinedButton(onClick = { pending = plan }) { Text("查看换乘地图") }
    })
    awaitingConsent?.let { action ->
        AlertDialog(
            onDismissRequest = { awaitingConsent = null },
            title = { Text(stringResource(R.string.transfer_privacy)) },
            text = {
                Column {
                    Text(stringResource(R.string.transfer_privacy_text))
                    AmapPolicyLink()
                    Text("同意后将记住你的选择，可在设置的隐私政策中撤回。")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    awaitingConsent = null
                    settings.transferConsent(true)
                    action()
                }) { Text("同意并查询") }
            },
            dismissButton = {
                TextButton(onClick = { awaitingConsent = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    pending?.let { plan ->
        MapConsent("打开换乘地图") {
            pending = null
            if (it) visible = plan
        }
    }
    visible?.let { plan -> TransferMap(plan) { visible = null } }
}

@Composable
private fun PositionAction(model: TransferViewModel) {
    val app = LocalContext.current.applicationContext
    if (!remember(app) { app.supportsLocation() }) {
        Text("设备不支持定位，请选择起点站。")
        return
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var request by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf<NearbyStatus?>(null) }
    var consent by remember { mutableStateOf(false) }
    val trip by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(trip.picking, trip.start, trip.end, trip.loading) {
        if (status == NearbyStatus.Loading) {
            request?.cancel()
            status = null
        }
    }
    fun locate() {
        status = NearbyStatus.Loading
        request = scope.launch {
            val result = try {
                AmapNearby(app).locate()
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                NearbyStatus.PermissionRequired
            } catch (_: Exception) {
                NearbyStatus.Failed
            }
            status = result
            if (result is NearbyStatus.Ready && result.center != null) {
                val label = when {
                    result.mock -> "当前位置（模拟位置）"
                    result.approximate -> "当前位置（大致位置）"
                    else -> "当前位置"
                }
                model.usePosition(BusStop(StopKey(Network(City.ZHUHAI.code, "device"), "origin"),
                    label, System.currentTimeMillis(), result.center.latitude, result.center.longitude))
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (app.canLocate()) locate() else status = NearbyStatus.PermissionRequired
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                request?.cancel()
                status = null
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            request?.cancel()
            lifecycle.removeObserver(observer)
        }
    }
    TextButton(onClick = { consent = true }, enabled = status != NearbyStatus.Loading && !trip.loading) {
        Text("使用当前位置")
    }
    status?.let { if (it !is NearbyStatus.Ready) NearbyMessage(it) }
    if (consent) AlertDialog(
        onDismissRequest = { consent = false },
        title = { Text("使用当前位置作为起点") },
        text = { Text("使用一次系统前台定位和高德坐标转换。查询方案时会向高德提供位置坐标。大致位置可能影响上车站选择。") },
        confirmButton = {
            Button(onClick = {
                consent = false
                if (app.canLocate()) locate() else permission.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
            }) { Text("同意并定位") }
        },
        dismissButton = { TextButton(onClick = { consent = false }) { Text("取消") } },
    )
}
