package com.flight.traffic.feature.transfer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.flight.traffic.ui.*
import com.flight.traffic.feature.detail.DetailPage
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS
import com.flight.traffic.feature.nearby.NearbyMessage
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onVisibilityChanged
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.repository.GeoPoint
import com.flight.traffic.domain.repository.distanceMeters
import kotlin.math.roundToInt
import com.flight.traffic.domain.repository.NearbyStatus
import com.flight.traffic.feature.settings.SettingsGroup
import com.flight.traffic.feature.settings.CardNote
import com.flight.traffic.feature.settings.SettingsGroupGap
import com.flight.traffic.feature.settings.SettingsTextInset
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flight.traffic.R

@Composable
internal fun TransferScreen(
    model: TransferViewModel,
    demo: Boolean,
    onBack: () -> Unit,
    nearby: (@Composable (content: @Composable (NearbyStatus, () -> Unit) -> Unit) -> Unit)? = null,
) {
    val state by model.state.collectAsStateWithLifecycle()
    BackHandler(enabled = state.picking != null) { model.choose(null) }
    AnimatedContent(
        targetState = state,
        contentKey = { it.picking },
        transitionSpec = {
            val direction = if (targetState.picking == null) -1 else 1
            slideInHorizontally(tween(PAGE_SLIDE_MS)) { it * direction } togetherWith
                slideOutHorizontally(tween(PAGE_SLIDE_MS)) { -it * direction }
        },
        label = "TransferPicker",
    ) { page ->
        when {
            page.picking == null -> TransferForm(model, page, demo, onBack)
            nearby == null -> StationPicker(model, page, demo)
            else -> nearby { status, locate -> StationPicker(model, page, demo, status, locate) }
        }
    }
}

@Composable
private fun TransferForm(model: TransferViewModel, state: TransferState, demo: Boolean, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader(stringResource(R.string.transfer_title), onBack) {
            Box(Modifier.padding(end = 4.dp)) {
                HeaderIconButton(
                    R.drawable.ic_transfer, stringResource(R.string.swap_stops), model::swap,
                    enabled = state.start != null || state.end != null,
                )
            }
        }
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().secondaryScroll()
                .padding(SecondaryContentPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
        ) {
            EndpointRow(R.string.origin, state.start?.name, R.string.select_start) {
                model.pick(Endpoint.START)
            }
            Column {
                EndpointRow(R.string.destination, state.end?.name, R.string.select_end) {
                    model.pick(Endpoint.END)
                }
                if (state.sameStop) CardNote(stringResource(R.string.same_stop), MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = model::plan,
                enabled = model.available && state.valid && !state.loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.plan_trip)) }
            if (!model.available) {
                Text(stringResource(if (demo) R.string.demo_notice else R.string.cache_notice),
                    color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.transfer_note), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.plan_hint), style = MaterialTheme.typography.bodyMedium)
            }
            if (state.picking == null) {
                if (state.loading) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (state.failed) { Text(stringResource(R.string.plan_failed) + state.errorCode.suffix()) }
                if (state.plans?.isEmpty() == true) { Text(stringResource(R.string.plan_none)) }
            }
        }
    }
}

@Composable
private fun StationPicker(
    model: TransferViewModel,
    state: TransferState,
    demo: Boolean,
    nearby: NearbyStatus? = null,
    locate: () -> Unit = {},
) {
    val title = if (state.picking == Endpoint.START) R.string.select_start else R.string.select_end
    val showNearby = nearby != null && state.query.isBlank()
    val center = (nearby as? NearbyStatus.Ready)?.center
    val list = rememberLazyListState()
    Box(Modifier.fillMaxSize().imePadding()) {
        DetailPage(
            header = { TrafficHeader(stringResource(title), { model.choose(null) }) },
            mapLabel = "",
            loading = (showNearby && nearby == NearbyStatus.Loading) || (state.loading && state.matches.isEmpty()),
            startAction = {
                BottomSearchField(
                    query = state.query,
                    label = stringResource(R.string.stop_hint),
                ) {
                    model.filter(it)
                    list.requestScrollToItem(0)
                }
            },
        ) { padding ->
            SecondaryLazyColumn(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                state = list,
                contentPadding = padding,
                verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
            ) {
                if (showNearby && nearby != null) {
                    if (nearby is NearbyStatus.Ready && nearby.stops.isNotEmpty()) {
                        item {
                            SettingsGroup(R.string.nearby) {
                                Surface(shape = MaterialTheme.shapes.large) {
                                    Column {
                                        nearby.stops.forEachIndexed { index, row ->
                                            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                                            StationRow(model, row.stop, meters = row.meters)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Column(Modifier.padding(horizontal = SettingsTextInset)) {
                                NearbyMessage(nearby)
                                if (nearby != NearbyStatus.Unavailable) {
                                    TextButton(onClick = locate) { Text(stringResource(R.string.reload)) }
                                }
                            }
                        }
                    }
                    return@SecondaryLazyColumn
                }
                if (!model.available) item {
                    CardNote(stringResource(if (demo) R.string.demo_notice else R.string.pick_hint))
                }
                items(state.matches) { stop ->
                    Surface(shape = MaterialTheme.shapes.large) {
                        StationRow(model, stop, center = center)
                    }
                }
                when {
                    state.loading -> item { Box(Modifier.fillMaxWidth(), Alignment.Center) { CircularProgressIndicator() } }
                    state.failed -> item {
                        Column {
                            CardNote(stringResource(R.string.search_failed) + state.errorCode.suffix(), MaterialTheme.colorScheme.error)
                            TextButton(onClick = if (state.hasMore) model::loadMore else model::search) {
                                Text(stringResource(R.string.reload))
                            }
                        }
                    }
                    state.hasMore -> item(key = "nextPage") {
                        Spacer(Modifier.height(1.dp))
                        LaunchedEffect(state.query, state.loadedPage) { model.loadMore() }
                    }
                    state.searched && state.matches.isEmpty() -> item { CardNote(stringResource(R.string.no_results)) }
                }
            }
        }
    }
}

@Composable
private fun StationRow(
    model: TransferViewModel,
    stop: BusStop,
    meters: Int? = null,
    center: GeoPoint? = null,
) {
    val point = if (stop.latitude != null && stop.longitude != null) GeoPoint(stop.latitude, stop.longitude) else null
    val distance = meters ?: if (center != null && point != null) distanceMeters(center, point).roundToInt() else null
    var visible by remember { mutableStateOf(false) }
    var address by remember(point) { mutableStateOf<String?>(null) }
    LaunchedEffect(visible, point) {
        if (visible && point != null && model.available && address == null) address = model.stationAddress(point)
    }
    Row(
        Modifier.fillMaxWidth().testTag(if (meters == null) "transferChoice" else "nearbyName")
            .onVisibilityChanged(minDurationMs = 200) { visible = it }
            .clickable { model.choose(stop) }.padding(SettingsTextInset),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stop.name, style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            if (model.available && point != null) {
                Text(
                    address.orEmpty(), Modifier.testTag("stationAddress"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (distance != null) {
            Text(
                stationDistance(distance),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

internal fun stationDistance(meters: Int): String {
    if (meters < 1000) return "${meters}m"
    val tenths = (meters / 100.0).roundToInt()
    val fraction = tenths % 10
    return if (fraction == 0) "${tenths / 10}km" else "${tenths / 10}.${fraction}km"
}

private fun Int?.suffix() = this?.let { "（高德错误码 $it）" }.orEmpty()

@Composable
private fun EndpointRow(label: Int, name: String?, hint: Int, onClick: () -> Unit) {
    SettingsGroup(label) {
        Surface(onClick = onClick, shape = MaterialTheme.shapes.large) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = SettingsTextInset, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(name ?: stringResource(hint), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                MenuChevron(Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
