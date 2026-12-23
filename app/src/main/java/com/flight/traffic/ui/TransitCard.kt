package com.flight.traffic.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.feature.settings.SettingsChevron
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.repository.GeoPoint
import com.flight.traffic.domain.repository.distanceMeters
import kotlin.math.roundToInt

@Composable
internal fun TransitCard(
    name: String,
    route: Boolean,
    direction: String? = null,
    enabled: Boolean = true,
    station: BusStop? = null,
    addresses: StationAddressState? = null,
    center: GeoPoint? = null,
    note: String? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().testTag(if (route) "onlineRow" else "stationRow"),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            Modifier.cardRow(twoLines = station != null && (
                note != null || (addresses != null && station.latitude != null && station.longitude != null)
            )),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painterResource(if (route) R.drawable.ic_bus else R.drawable.ic_bus_stop),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            if (station != null) {
                StationText(
                    station, Modifier.weight(1f), addresses,
                    supportingText = note,
                    nameColor = MaterialTheme.colorScheme.onSurface,
                )
                if (center != null && station.latitude != null && station.longitude != null) {
                    val point = GeoPoint(station.latitude, station.longitude)
                    Text(
                        stationDistance(distanceMeters(center, point).roundToInt()),
                        Modifier.testTag("stationDistance"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            } else {
                Text(name, Modifier.weight(0.35f), style = MaterialTheme.typography.titleMedium)
            }
            if (!direction.isNullOrBlank()) {
                DirectionText(
                    direction,
                    Modifier.weight(0.65f).testTag("onlineDirection"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
            SettingsChevron()
        }
    }
}
