package com.flight.traffic.domain.repository

import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.model.Network
import kotlin.math.*

internal fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
    val lat = Math.toRadians(b.latitude - a.latitude)
    val lon = Math.toRadians(b.longitude - a.longitude)
    val h = sin(lat / 2).pow(2) + cos(Math.toRadians(a.latitude)) *
        cos(Math.toRadians(b.latitude)) * sin(lon / 2).pow(2)
    return 12742000 * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

data class NearbyStop(val stop: BusStop, val meters: Int, val lines: List<String>)

sealed interface NearbyStatus {
    data object Idle : NearbyStatus
    data object Timeout : NearbyStatus
    data object OutsideCity : NearbyStatus
    data class SearchError(val failure: LineFailure) : NearbyStatus
    data object Loading : NearbyStatus
    data object Unavailable : NearbyStatus
    data object PermissionRequired : NearbyStatus
    data object LocationDisabled : NearbyStatus
    data object Failed : NearbyStatus
    data class Ready(
        val stops: List<NearbyStop>,
        val center: GeoPoint? = null,
        val accuracy: Int? = null,
        val approximate: Boolean = false,
        val mock: Boolean = false,
    ) : NearbyStatus
}

fun interface NearbySource {
    suspend fun nearby(network: Network): NearbyStatus
}

data class TransitLeg(
    val line: String,
    val board: String,
    val alight: String,
    val from: GeoPoint? = null,
    val to: GeoPoint? = null,
    val walkBefore: Boolean = false,
)

data class TransitSegment(val walking: Boolean, val points: List<GeoPoint>)

data class TransitPlan(
    val minutes: Int,
    val walkingMeters: Int,
    val legs: List<TransitLeg>,
    val segments: List<TransitSegment> = emptyList(),
    val origin: String = legs.first().board,
    val destination: String = legs.last().alight,
    val walkAfter: Boolean = false,
) {
    val transfers get() = (legs.size - 1).coerceAtLeast(0)

    // Estimates and map polylines may change between searches for the same itinerary.
    val itinerary: String = buildString {
        fun field(value: String) { append(value.length).append(':').append(value) }
        field(origin)
        field(destination)
        for (leg in legs) {
            field(leg.line)
            field(leg.board)
            field(leg.alight)
            field(leg.from.toString())
            field(leg.to.toString())
        }
    }
}

fun interface TransitPlanner {
    suspend fun plan(start: BusStop, end: BusStop): List<TransitPlan>
}
