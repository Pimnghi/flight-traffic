package com.flight.traffic.domain.repository

import com.flight.traffic.domain.model.BusRoute
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.model.RouteDetail

interface LineSearch {
    suspend fun search(city: City, keyword: String, page: Int): LinePage
    suspend fun stations(city: City, keyword: String, page: Int): StationPage
    suspend fun detail(route: BusRoute): LineGeometry
}

data class GeoPoint(val latitude: Double, val longitude: Double)

data class LineGeometry(
    val detail: RouteDetail,
    val path: List<GeoPoint>,
)

sealed interface TransitPage { val hasNext: Boolean }

data class LinePage(val routes: List<BusRoute>, override val hasNext: Boolean) : TransitPage

data class StationInfo(val stop: BusStop, val routes: List<BusRoute>)

data class StationPage(val stations: List<StationInfo>, override val hasNext: Boolean) : TransitPage

enum class LineIssue { AUTH, LIMIT, NETWORK, INVALID_DATA, SERVICE }

class LineFailure(val issue: LineIssue, val code: Int? = null) : Exception()
