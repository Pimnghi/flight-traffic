package com.flight.traffic.feature.transfer

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.flight.traffic.R
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flight.traffic.BuildConfig
import com.flight.traffic.data.remote.amap.*
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.domain.repository.*
import com.flight.traffic.FLightTrafficApplication
import com.flight.traffic.feature.nearby.DeviceLocation
import com.flight.traffic.feature.nearby.NearbyViewModel
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS

@Composable
internal fun OnlineTransfer(catalog: SearchCatalog, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as FLightTrafficApplication
    if (!BuildConfig.HAS_MAP_KEY) {
        Column {
            com.flight.traffic.ui.TrafficHeader(stringResource(R.string.transfer_title), onBack)
            Text("当前版本未配置高德 Key", Modifier.padding(horizontal = 16.dp))
        }
        return
    }
    val model = viewModel {
        TransferViewModel(
            catalog, planner = AmapTransitPlanner(app), online = AmapLineSearch(app, forTransfer = true),
            stationAddress = StationAddresses(app)::lookup,
        )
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
            TransferScreen(model, demo = false, onBack = onBack) { content ->
                val nearby = viewModel(key = "transferNearby") {
                    NearbyViewModel(catalog, app.transitRepository, AmapNearby(app))
                }
                DeviceLocation(nearby) { status, requesting, locate ->
                    content(if (requesting) NearbyStatus.Loading else status, locate)
                }
            }
        } else {
            var visible by remember { mutableStateOf<TransitPlan?>(null) }
            TransferPlansScreen(plans, model::dismissPlans) { visible = it }
            visible?.let { plan -> TransferMap(plan) { visible = null } }
        }
    }
}
