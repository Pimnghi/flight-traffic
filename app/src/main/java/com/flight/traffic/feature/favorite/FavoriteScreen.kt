package com.flight.traffic.feature.favorite

import com.flight.traffic.domain.model.routeDisplayName
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import com.flight.traffic.feature.navigation.SlidingTab
import com.flight.traffic.feature.navigation.SlidingTabBar
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.domain.repository.TransitPlan
import com.flight.traffic.ui.DirectionText
import com.flight.traffic.ui.TransitCard
import com.flight.traffic.ui.PageTitle
import com.flight.traffic.ui.theme.sectionTitle
import com.flight.traffic.ui.TrafficStatus
import androidx.compose.ui.semantics.semantics
import com.flight.traffic.domain.model.TransitKey
import com.flight.traffic.domain.model.directionLabel

@Composable
internal fun FavoriteScreen(
    state: FavoriteState,
    demo: Boolean,
    onOpen: (TransitKey) -> Unit,
    onReload: () -> Unit,
    onPlan: (TransitPlan) -> Unit = {},
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val emptyLabel = when (tab) {
        0 -> R.string.favorites_empty.takeIf { state.routes.isEmpty() }
        1 -> R.string.saved_stops_empty.takeIf { state.stops.isEmpty() }
        else -> R.string.saved_plans_empty.takeIf { state.plans.isEmpty() }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageTitle(R.string.saved, Modifier.weight(1f))
                val view = LocalView.current
                val tick: () -> Unit = { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
                SlidingTabBar(
                    items = listOf(
                        SlidingTab(
                            label = null, icon = R.drawable.ic_bus, selectedIcon = R.drawable.ic_bus_selected,
                            description = stringResource(R.string.saved_routes, state.routes.size),
                        ),
                        SlidingTab(
                            label = null, icon = R.drawable.ic_pin, selectedIcon = R.drawable.ic_pin_filled,
                            description = stringResource(R.string.saved_stops, state.stops.size),
                        ),
                        SlidingTab(
                            label = null, icon = R.drawable.ic_transfer, selectedIcon = R.drawable.ic_swap_horiz,
                            description = "换乘（${state.plans.size}）",
                        ),
                    ),
                    selected = tab,
                    height = 40.dp,
                    indicatorTag = "favoriteIndicator",
                    onClick = {
                        if (it != tab) {
                            tab = it
                            tick()
                        }
                    },
                    onCross = tick,
                    onSnap = { tab = it },
                )
            }
            LazyColumn(
                Modifier.widthIn(max = 600.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (tab == 2) 12.dp else 16.dp),
            ) {
                if (demo) item { Text(stringResource(R.string.demo_notice), color = MaterialTheme.colorScheme.primary) }
                if (state.failed) {
                    item { FavoriteError(onReload) }
                } else if (state.busy) {
                    item { TrafficStatus(stringResource(R.string.loading_favorites), loading = true) }
                }
                val showStops = tab == 1
                if (tab == 2) {
                    items(state.plans, key = { it.itinerary }) { plan ->
                        Surface(onClick = { onPlan(plan) }, shape = MaterialTheme.shapes.large) {
                            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                                DirectionText("${plan.origin} → ${plan.destination}", style = MaterialTheme.typography.titleMedium)
                                DirectionText(plan.legs.joinToString(" → ") { it.line.routeDisplayName() }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else if (showStops) {
                    items(state.stops) { stop ->
                        TransitCard(stop.name, route = false, enabled = !state.busy) { onOpen(stop.key) }
                    }
                } else {
                    items(state.routes) { route ->
                        val direction = if (route.key in state.reverseKeys && route.origin != null && route.destination != null) {
                            "${route.origin} ↔ ${route.destination}"
                        } else route.directionLabel()
                        TransitCard(
                            name = route.name.routeDisplayName(),
                            route = true,
                            direction = direction,
                            enabled = !state.busy,
                        ) { onOpen(route.key) }
                    }
                }
            }
        }
        if (emptyLabel != null && !state.busy && !state.failed) {
            Column(
                Modifier.align(Alignment.Center).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(painterResource(R.drawable.ic_favorite), null, Modifier.size(40.dp), MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(emptyLabel),
                    style = MaterialTheme.typography.sectionTitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun FavoriteError(onReload: () -> Unit) {
    TrafficStatus(stringResource(R.string.saved_failed), error = true, onRetry = onReload)
}
