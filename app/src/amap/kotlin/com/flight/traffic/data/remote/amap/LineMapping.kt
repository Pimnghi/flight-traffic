package com.flight.traffic.data.remote.amap

import com.amap.api.services.busline.BusLineItem
import com.amap.api.services.core.LatLonPoint
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.*
import java.text.SimpleDateFormat
import java.util.Locale

internal fun invalidLine(): Nothing = throw LineFailure(LineIssue.INVALID_DATA)

internal fun String.lineName() = substringBefore('(').substringBefore('（').trim()

internal fun BusRoute.reverseIn(routes: List<BusRoute>): BusRoute? {
    if (origin == null || destination == null || origin == destination) return null
    return routes.singleOrNull {
        it.key.network == key.network && it.key.id != key.id &&
            it.name.lineName() == name.lineName() &&
            it.origin == destination && it.destination == origin
    }
}

internal fun fareLabel(base: Float, total: Float): String? {
    fun Float.yuan() = toString().removeSuffix(".0") + " 元"
    val start = base.isFinite() && base > 0
    val full = total.isFinite() && total > 0
    return when {
        start && full && total < base -> null
        start && full && base == total -> base.yuan()
        start && full -> base.yuan() + " 起，全程 " + total.yuan()
        start -> base.yuan() + " 起"
        full -> "全程 " + total.yuan()
        else -> null
    }
}

private fun LatLonPoint.point() = if (
    latitude in -90.0..90.0 && longitude in -180.0..180.0 && (latitude != 0.0 || longitude != 0.0)
) GeoPoint(latitude, longitude) else null

internal fun BusLineItem.toGeometry(summary: BusRoute, now: Long): LineGeometry {
    val network = summary.key.network
    val stops = busStations.orEmpty().map { station ->
        val id = station.busStationId?.trim()?.takeIf { it.isNotEmpty() } ?: invalidLine()
        val name = station.busStationName?.trim()?.takeIf { it.isNotEmpty() } ?: invalidLine()
        val point = station.latLonPoint?.point()
        BusStop(StopKey(network, id), name, now, point?.latitude, point?.longitude)
    }
    if (stops.size < 2) invalidLine()
    val time = SimpleDateFormat("HH:mm", Locale.CHINA)
    val route = summary.copy(
        number = summary.name.lineName().takeIf { it.any(Char::isDigit) },
        firstBus = firstBusTime?.let(time::format),
        lastBus = lastBusTime?.let(time::format),
        fare = fareLabel(basicPrice, totalPrice),
        updatedAt = now,
    )
    val points = directionsCoordinates.orEmpty().map { it.point() }
    val path = if (points.any { it == null }) emptyList() else points.filterNotNull()
    return LineGeometry(RouteDetail(route, stops), path)
}
