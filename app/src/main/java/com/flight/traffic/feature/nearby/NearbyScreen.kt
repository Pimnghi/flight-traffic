package com.flight.traffic.feature.nearby

import com.flight.traffic.domain.model.routeDisplayName
import com.flight.traffic.ui.StationAddressState
import com.flight.traffic.ui.StationText
import com.flight.traffic.ui.cardRow
import com.flight.traffic.ui.stationDistance
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import com.flight.traffic.feature.settings.SettingsGroupGap
import com.flight.traffic.feature.settings.SettingsTextInset
import com.flight.traffic.ui.SecondaryLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.ui.SecondaryContentPadding
import com.flight.traffic.ui.TrafficHeader
import com.flight.traffic.ui.LoadingPage
import com.flight.traffic.domain.model.StopKey
import com.flight.traffic.domain.repository.NearbyStatus
import com.flight.traffic.domain.repository.NearbyStop

@Composable
internal fun NearbyScreen(
    state: NearbyStatus,
    demo: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onStop: (StopKey) -> Unit,
) {
    LoadingPage(state == NearbyStatus.Loading, header = {
        TrafficHeader(stringResource(R.string.nearby), onBack) {
            TextButton(onClick = onRefresh, enabled = state != NearbyStatus.Loading) {
                Text(stringResource(R.string.reload))
            }
        }
    }) {
        SecondaryLazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = SecondaryContentPadding,
            verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
        ) {
            if (demo) item {
                Text(stringResource(R.string.demo_notice), color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.nearby_reference), style = MaterialTheme.typography.bodyMedium)
            }
            if (state !is NearbyStatus.Ready || state.stops.isEmpty()) item { NearbyMessage(state) }
            if (state is NearbyStatus.Ready) {
                items(state.stops) { row -> NearbyRow(row) { onStop(row.stop.key) } }
            }
        }
    }
}

@Composable
internal fun NearbyMessage(state: NearbyStatus) {
    val message = when (state) {
        NearbyStatus.Idle -> return
        NearbyStatus.Timeout -> R.string.nearby_timeout
        NearbyStatus.OutsideCity -> R.string.nearby_outside
        is NearbyStatus.SearchError -> R.string.nearby_failure
        NearbyStatus.Loading -> return LinearProgressIndicator(Modifier.fillMaxWidth())
        NearbyStatus.Unavailable -> R.string.nearby_empty
        NearbyStatus.PermissionRequired -> R.string.nearby_permission
        NearbyStatus.LocationDisabled -> R.string.nearby_disabled
        NearbyStatus.Failed -> R.string.nearby_failure
        is NearbyStatus.Ready -> if (state.stops.isEmpty()) R.string.nearby_none else return
    }
    Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun NearbyRow(
    row: NearbyStop,
    selected: Boolean = false,
    addresses: StationAddressState? = null,
    onVerify: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(
            Modifier.fillMaxWidth().cardRow(twoLines = true, horizontal = 0.dp).padding(start = SettingsTextInset),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_bus_stop),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            StationText(
                stop = row.stop,
                modifier = Modifier.weight(1f),
                addresses = addresses,
                nameModifier = Modifier.testTag("nearbyName"),
                supportingText = row.lines.takeIf { it.isNotEmpty() }
                    ?.map { it.routeDisplayName() }?.distinct()?.joinToString("、"),
            )
            val action = if (onVerify == null) Modifier else Modifier.clickable(
                onClickLabel = stringResource(R.string.nearby_verify), onClick = onVerify,
            )
            Box(action.padding(end = SettingsTextInset, top = 12.dp, bottom = 12.dp)) {
                Text(
                    stationDistance(row.meters),
                    Modifier.testTag("nearbyMeters"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}
