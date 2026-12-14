package com.flight.traffic.domain.repository

import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.model.Network

data class NearbyStop(val stop: BusStop, val meters: Int, val lines: List<String>)

sealed interface NearbyStatus {
    data object Loading : NearbyStatus
    data object Unavailable : NearbyStatus
    data object PermissionRequired : NearbyStatus
    data object LocationDisabled : NearbyStatus
    data object Failed : NearbyStatus
    data class Ready(val stops: List<NearbyStop>) : NearbyStatus
}

fun interface NearbySource {
    suspend fun nearby(network: Network): NearbyStatus
}

data class TransitLeg(val line: String, val board: String, val alight: String)

data class TransitPlan(val minutes: Int, val walkingMeters: Int, val legs: List<TransitLeg>)

fun interface TransitPlanner {
    suspend fun plan(start: BusStop, end: BusStop): List<TransitPlan>
}
