package com.flight.traffic.feature.favorite

import com.flight.traffic.domain.model.routeDisplayName
import com.flight.traffic.feature.navigation.SlidingTab
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS
import androidx.compose.animation.core.tween
import com.flight.traffic.ui.HeaderTabs
import com.flight.traffic.feature.settings.SettingsChevron
import com.flight.traffic.feature.settings.SettingsTextInset
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.domain.repository.TransitPlan
import com.flight.traffic.ui.DirectionText
import com.flight.traffic.ui.TransitCard
import com.flight.traffic.ui.StationAddressState
import com.flight.traffic.ui.PageTitle
import com.flight.traffic.ui.TrafficStatus
import com.flight.traffic.domain.model.TransitKey
import com.flight.traffic.domain.model.directionLabel

@Composable
internal fun FavoriteScreen(
    state: FavoriteState,
    demo: Boolean,
    onOpen: (TransitKey) -> Unit,
    onReload: () -> Unit,
    onPlan: (TransitPlan) -> Unit = {},
    addresses: StationAddressState? = null,
) {
    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    var directTarget by remember { mutableStateOf<Int?>(null) }
    val tab = directTarget ?: pager.currentPage
    val emptyLabel = when (tab) {
        0 -> R.string.favorites_empty.takeIf { state.routes.isEmpty() }
        1 -> R.string.saved_stops_empty.takeIf { state.stops.isEmpty() }
        else -> R.string.saved_plans_empty.takeIf { state.plans.isEmpty() }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PageTitle(R.string.saved)
                HeaderTabs(
                    modifier = Modifier.fillMaxWidth().testTag("favoriteTabs"),
                    items = listOf(
                        SlidingTab(
                            label = R.string.route_type,
                            description = stringResource(R.string.saved_routes, state.routes.size),
                        ),
                        SlidingTab(
                            label = R.string.stop_type,
                            description = stringResource(R.string.saved_stops, state.stops.size),
                        ),
                        SlidingTab(
                            label = R.string.plan_type,
                            description = stringResource(R.string.saved_plans, state.plans.size),
                        ),
                    ),
                    selected = tab,
                    indicatorTag = "favoriteIndicator",
                    onSelect = { index ->
                        scope.launch {
                            if (directTarget != null) return@launch
                            if (kotlin.math.abs(index - pager.currentPage) == 2) {
                                // Slide one viewport, then restore the normal swipe order without animating.
                                directTarget = index
                                try {
                                    pager.animateScrollToPage(1, animationSpec = tween(PAGE_SLIDE_MS))
                                    pager.scrollToPage(index)
                                } finally {
                                    directTarget = null
                                }
                            } else {
                                pager.animateScrollToPage(index)
                            }
                        }
                    },
                )
            }
            HorizontalPager(
                pager, Modifier.fillMaxSize(), pageSpacing = 16.dp,
                userScrollEnabled = directTarget == null,
            ) { position ->
                val page = if (position == 1) directTarget ?: position else position
                key(page) {
                    LazyColumn(
                        Modifier.widthIn(max = 600.dp).fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (page == 2) 12.dp else 16.dp),
                    ) {
                        if (demo) item { Text(stringResource(R.string.demo_notice), color = MaterialTheme.colorScheme.primary) }
                        if (state.failed) {
                            item { FavoriteError(onReload) }
                        } else if (state.busy) {
                            item { TrafficStatus(stringResource(R.string.loading_favorites), loading = true) }
                        }
                        val showStops = page == 1
                        if (page == 2) {
                            items(state.plans, key = { it.itinerary }) { plan ->
                                Surface(onClick = { onPlan(plan) }, shape = MaterialTheme.shapes.large) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(SettingsTextInset),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            painterResource(R.drawable.ic_trip_plan),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Column(
                                            Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            DirectionText("${plan.origin} → ${plan.destination}", style = MaterialTheme.typography.titleMedium)
                                            DirectionText(
                                                plan.legs.joinToString(" → ") { it.line.routeDisplayName() },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        SettingsChevron()
                                    }
                                }
                            }
                        } else if (showStops) {
                            items(state.stops) { stop ->
                                TransitCard(stop.name, route = false, enabled = !state.busy,
                                    station = stop, addresses = addresses) { onOpen(stop.key) }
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
            }
        }
        if (emptyLabel != null && !state.busy && !state.failed) {
            com.flight.traffic.ui.CenteredHint(R.drawable.ic_favorite, emptyLabel, Modifier.fillMaxSize())
        }
    }
}

@Composable
internal fun FavoriteError(onReload: () -> Unit) {
    TrafficStatus(stringResource(R.string.saved_failed), error = true, onRetry = onReload)
}
