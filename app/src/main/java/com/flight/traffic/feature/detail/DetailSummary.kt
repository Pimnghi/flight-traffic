package com.flight.traffic.feature.detail

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.GeoPoint
import com.flight.traffic.feature.settings.SettingValueRow
import com.flight.traffic.feature.settings.SettingsGroupGap
import com.flight.traffic.feature.settings.SettingsTextInset
import com.flight.traffic.ui.DirectionText
import com.flight.traffic.ui.StationAddressState
import com.flight.traffic.ui.theme.sectionTitle
import java.util.Locale

@Composable
private fun SummaryCard(
    @DrawableRes icon: Int,
    name: String,
    nameTag: String,
    subtitle: @Composable () -> Unit,
    values: @Composable () -> Unit,
) {
    Surface(shape = MaterialTheme.shapes.large) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = SettingsTextInset, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(icon), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        name, Modifier.testTag(nameTag), style = MaterialTheme.typography.sectionTitle,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                    )
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                        ProvideTextStyle(MaterialTheme.typography.sectionTitle) { subtitle() }
                    }
                }
            }
            values()
        }
    }
}

@Composable
private fun SummaryValue(label: String, value: String?) {
    HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
    SettingValueRow(label, value?.takeIf { it.isNotBlank() } ?: stringResource(R.string.unknown_value))
}

@Composable
internal fun RouteSummaryCard(detail: RouteDetail, reverse: BusRoute?) {
    val route = detail.route
    SummaryCard(R.drawable.ic_bus, route.name.routeDisplayName(), "detailName", subtitle = {
        DirectionText(RouteOption(route, reverse).label, Modifier.testTag("detailDirection"))
    }) {
        SummaryValue(stringResource(R.string.first_bus), route.firstLabel)
        SummaryValue(stringResource(R.string.last_bus), route.lastLabel)
        SummaryValue(stringResource(R.string.fare), route.fareLabel)
    }
    detail.viaLabel()?.let { via ->
        Spacer(Modifier.height(SettingsGroupGap))
        Surface(shape = MaterialTheme.shapes.large) {
            SettingValueRow("经", via)
        }
    }
    if (route.regionHint) Text(stringResource(R.string.region_warning))
}

@Composable
internal fun StationSummaryCard(stop: BusStop, addresses: StationAddressState? = null) {
    val point = if (stop.latitude != null && stop.longitude != null) GeoPoint(stop.latitude, stop.longitude) else null
    LaunchedEffect(addresses, point, stop.address) {
        if (point != null && stop.address == null) addresses?.load(point)
    }
    SummaryCard(R.drawable.ic_signpost, stop.name, "stationName", subtitle = {
        Text(stop.address ?: point?.let { addresses?.get(it) } ?: "暂无地址", Modifier.testTag("stationAddress"))
    }) {
        Column(Modifier.testTag("stationLocation").semantics(mergeDescendants = true) {}) {
            SummaryValue("经度", stop.longitude?.let { String.format(Locale.ROOT, "%.5f", it) })
            SummaryValue("纬度", stop.latitude?.let { String.format(Locale.ROOT, "%.5f", it) })
        }
    }
}
