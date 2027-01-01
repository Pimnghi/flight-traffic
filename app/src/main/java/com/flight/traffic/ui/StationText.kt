package com.flight.traffic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.repository.GeoPoint
import kotlin.math.roundToInt
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Keep completed lookups (including empty results) for the lifetime of the list, not its rows.
internal class StationAddressState(private val lookup: suspend (GeoPoint) -> String?) {
    private val results = mutableStateMapOf<GeoPoint, String?>()
    private val requests = Mutex()

    operator fun get(point: GeoPoint): String? = results[point]

    fun retain(stops: List<BusStop>) {
        val points = stops.mapNotNullTo(mutableSetOf()) { stop ->
            if (stop.latitude == null || stop.longitude == null) null else GeoPoint(stop.latitude, stop.longitude)
        }
        results.keys.retainAll(points)
    }

    suspend fun load(point: GeoPoint) {
        if (point in results) return
        requests.withLock {
            if (point !in results) results[point] = lookup(point)
        }
    }
}

@Composable
internal fun StationText(
    stop: BusStop,
    modifier: Modifier = Modifier,
    addresses: StationAddressState? = null,
    supportingText: String? = null,
    nameModifier: Modifier = Modifier,
    nameColor: Color = MaterialTheme.colorScheme.primary,
) {
    val point = if (addresses != null && stop.latitude != null && stop.longitude != null) {
        GeoPoint(stop.latitude, stop.longitude)
    } else null
    var visible by remember { mutableStateOf(false) }
    val address = stop.address ?: point?.let { addresses?.get(it) }
    LaunchedEffect(visible, point, addresses, stop.address) {
        if (visible && point != null && stop.address == null) addresses?.load(point)
    }
    Column(
        modifier.onVisibilityChanged(minDurationMs = 200) { visible = it },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stop.name, nameModifier,
            style = MaterialTheme.typography.titleMedium,
            color = nameColor,
        )
        if (address != null || point != null || supportingText != null) {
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
