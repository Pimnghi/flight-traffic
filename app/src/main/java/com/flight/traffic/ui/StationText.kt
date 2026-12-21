package com.flight.traffic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.repository.GeoPoint
import kotlin.math.roundToInt

@Composable
internal fun StationText(
    stop: BusStop,
    modifier: Modifier = Modifier,
    lookup: (suspend (GeoPoint) -> String?)? = null,
    supportingText: String? = null,
    nameModifier: Modifier = Modifier,
) {
    val point = if (lookup != null && stop.latitude != null && stop.longitude != null) {
        GeoPoint(stop.latitude, stop.longitude)
    } else null
    var visible by remember { mutableStateOf(false) }
    var address by remember(point) { mutableStateOf<String?>(null) }
    LaunchedEffect(visible, point) {
        if (visible && point != null && address == null) address = lookup?.invoke(point)
    }
    Column(
        modifier.onVisibilityChanged(minDurationMs = 200) { visible = it },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stop.name, nameModifier,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        if (point != null || supportingText != null) {
            Text(
                address ?: supportingText.orEmpty(), Modifier.testTag("stationAddress"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
