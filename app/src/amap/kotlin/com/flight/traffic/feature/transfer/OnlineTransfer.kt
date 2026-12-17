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
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.*
import com.flight.traffic.feature.nearby.NearbyMessage
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun OnlineTransfer(catalog: SearchCatalog, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext
    if (!BuildConfig.HAS_MAP_KEY) {
        Column {
            com.flight.traffic.ui.TrafficHeader(stringResource(R.string.transfer_title), onBack)
            Text("当前版本未配置高德 Key", Modifier.padding(horizontal = 16.dp))
        }
        return
    }
    val model = viewModel {
        TransferViewModel(catalog, planner = AmapTransitPlanner(app), online = AmapLineSearch(app))
    }
    val state by model.state.collectAsStateWithLifecycle()
    // Share the activity's system bars and the insets already applied by the navigation host.
    BackHandler(enabled = !state.plans.isNullOrEmpty()) { model.dismissPlans() }
    AnimatedContent(
        targetState = state.plans.orEmpty(),
        contentKey = { it.isNotEmpty() },
        transitionSpec = {
            val direction = if (targetState.isEmpty()) -1 else 1
            slideInHorizontally(tween(PAGE_SLIDE_MS)) { it * direction } togetherWith
                slideOutHorizontally(tween(PAGE_SLIDE_MS)) { -it * direction }
        },
        label = "TransferPlans",
    ) { plans ->
        if (plans.isEmpty()) {
            TransferScreen(model, demo = false, onBack = onBack, position = { PositionAction(model) })
        } else {
            var visible by remember { mutableStateOf<TransitPlan?>(null) }
            TransferPlansScreen(plans, model::dismissPlans) { visible = it }
            visible?.let { plan -> TransferMap(plan) { visible = null } }
        }
    }
}

@Composable
private fun PositionAction(model: TransferViewModel) {
    val app = LocalContext.current.applicationContext
    if (!remember(app) { app.supportsLocation() }) {
        Text("设备不支持定位，请选择站点。")
        return
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var request by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf<NearbyStatus?>(null) }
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
                model.choose(BusStop(StopKey(Network(City.ZHUHAI.code, "device"), "current"),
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
    TextButton(
        onClick = {
            if (app.canLocate()) locate()
            else permission.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
        },
        enabled = status != NearbyStatus.Loading && !trip.loading,
    ) {
        Text("使用当前位置")
    }
    status?.let { if (it !is NearbyStatus.Ready) NearbyMessage(it) }
}
