package com.flight.traffic.feature.nearby

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.ui.TrafficHeader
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
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader(stringResource(R.string.nearby), onBack) {
            TextButton(onClick = onRefresh, enabled = state != NearbyStatus.Loading) {
                Text(stringResource(R.string.reload))
            }
        }
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (demo) item {
                Text(stringResource(R.string.demo_notice), color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.nearby_reference), style = MaterialTheme.typography.bodyMedium)
            }
            item { NearbyMessage(state) }
            if (state is NearbyStatus.Ready) {
                items(state.stops) { row -> NearbyRow(row, onStop) }
            }
        }
    }
}

@Composable
internal fun NearbyMessage(state: NearbyStatus) {
    val message = when (state) {
        NearbyStatus.Idle -> R.string.nearby_idle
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
internal fun NearbyRow(row: NearbyStop, onStop: (StopKey) -> Unit) {
    Surface(onClick = { onStop(row.stop.key) }, shape = MaterialTheme.shapes.medium) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(row.stop.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    row.lines.joinToString("、").ifBlank { stringResource(R.string.no_routes) },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(stringResource(R.string.nearby_distance, row.meters), color = MaterialTheme.colorScheme.primary)
        }
    }
}
