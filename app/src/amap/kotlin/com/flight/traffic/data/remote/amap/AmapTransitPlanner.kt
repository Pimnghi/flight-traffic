package com.flight.traffic.data.remote.amap

import android.content.Context
import com.amap.api.services.core.AMapException
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.route.BusPathV2
import com.amap.api.services.route.RouteSearchV2
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.repository.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.roundToInt

// Both station search and nearby POIs provide GCJ-02 coordinates, with distinct ID namespaces.
internal fun BusStop.isTransitEndpoint(): Boolean =
    key.network.city == City.ZHUHAI.code &&
        (key.network.source == "amap" || key.network.source == "amap-poi") &&
        latitude != null && longitude != null

internal class AmapTransitPlanner(private val app: Context) : TransitPlanner {
    override suspend fun plan(start: BusStop, end: BusStop) = withContext(Dispatchers.IO) {
        try {
            prepareSearch(app)
            val city = City.ZHUHAI.code
            fun BusStop.coordinate(): LatLonPoint {
                require(isTransitEndpoint())
                return LatLonPoint(requireNotNull(latitude), requireNotNull(longitude))
            }
            val endpoints = RouteSearchV2.FromAndTo(start.coordinate(), end.coordinate())
            val query = RouteSearchV2.BusRouteQuery(endpoints, RouteSearchV2.BusMode.BUS_DEFAULT, city, 0)
            query.cityd = city
            query.showFields = RouteSearchV2.ShowFields.COST or RouteSearchV2.ShowFields.POLINE
            val result = RouteSearchV2(app).calculateBusRoute(query) ?: invalidLine()
            result.paths.orEmpty().mapNotNull { it.toPlan(start.name, end.name) }
        } catch (e: AMapException) {
            throw LineFailure(lineIssue(e.errorCode), e.errorCode)
        } catch (_: LinkageError) {
            throw LineFailure(LineIssue.SERVICE)
        }
    }
}

internal fun transitPlan(
    seconds: Long, walk: Float, legs: List<TransitLeg>, geometry: List<TransitSegment>,
): TransitPlan? {
    if (legs.isEmpty() || seconds <= 0 || !walk.isFinite() || walk < 0) return null
    return TransitPlan(ceil(seconds / 60.0).toInt(), walk.roundToInt(), legs, geometry)
}

private fun BusPathV2.toPlan(origin: String, destination: String): TransitPlan? {
    val legs = mutableListOf<TransitLeg>()
    val geometry = mutableListOf<TransitSegment>()
    fun addPath(points: List<LatLonPoint>?, walking: Boolean) {
        val path = points?.map { it.point() ?: return } ?: return
        if (path.size > 1) geometry += TransitSegment(walking, path)
    }
    // Walking-only steps belong to the next boarding, or to the final destination.
    var pendingWalk = false
    for (step in steps.orEmpty()) {
        if (step.taxi != null || step.railway != null) return null
        step.walk?.let { walk ->
            if (walk.distance > 0 || walk.steps.orEmpty().any { it.distance > 0 }) pendingWalk = true
            walk.steps.orEmpty().forEach { addPath(it.polyline, true) }
        }
        // Lines in the same step are alternatives. Use one consistent itinerary.
        val line = step.busLines?.firstOrNull() ?: continue
        val from = line.departureBusStation ?: return null
        val to = line.arrivalBusStation ?: return null
        legs += TransitLeg(
            line.busLineName?.takeIf { it.isNotBlank() } ?: return null,
            from.busStationName?.takeIf { it.isNotBlank() } ?: return null,
            to.busStationName?.takeIf { it.isNotBlank() } ?: return null,
            from.latLonPoint?.point(), to.latLonPoint?.point(),
            walkBefore = pendingWalk,
        )
        pendingWalk = false
        addPath(line.polyline, false)
    }
    return transitPlan(duration, walkDistance, legs, geometry)?.copy(
        origin = origin, destination = destination, walkAfter = pendingWalk,
    )
}
