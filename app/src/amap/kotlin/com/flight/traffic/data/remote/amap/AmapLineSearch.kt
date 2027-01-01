package com.flight.traffic.data.remote.amap

import android.content.Context
import com.amap.api.services.busline.BusLineQuery
import com.amap.api.services.busline.BusLineSearch
import com.amap.api.services.busline.BusStationQuery
import com.amap.api.services.busline.BusStationSearch
import com.amap.api.services.core.AMapException
import com.amap.api.services.core.AMapException.*
import com.amap.api.services.core.ServiceSettings
import com.amap.api.services.poisearch.PoiSearchV2
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class AmapLineSearch(private val app: Context, private val forTransfer: Boolean = false) : LineSearch {
    // Called only after the user accepts the search disclosure.
    override suspend fun search(city: City, keyword: String, page: Int) = request {
        val query = BusLineQuery(keyword, BusLineQuery.SearchType.BY_LINE_NAME, city.label)
        query.pageNumber = page
        val result = BusLineSearch(app, query).searchBusLine() ?: invalidLine()
        val now = System.currentTimeMillis()
        val lines = result.busLines.orEmpty()
        val routes = lines.mapNotNull {
            lineSummary(city, it.busLineId, it.busLineName, it.originatingStation, it.terminalStation, now)
        }.distinctBy { it.key }
        if (lines.isNotEmpty() && routes.isEmpty()) invalidLine()
        LinePage(routes, routes.isNotEmpty() && page < result.pageCount)
    }

    override suspend fun stations(city: City, keyword: String, page: Int) = request {
        // BusStationSearch can return no results for one character. POI IDs are only for trip endpoints.
        if (forTransfer && keyword.length == 1) {
            val query = PoiSearchV2.Query(keyword, "150700", city.code).apply {
                setCityLimit(true)
                pageNum = page
                pageSize = 20
            }
            val result = PoiSearchV2(app, query).searchPOI() ?: invalidLine()
            val network = Network(city.code, "amap-poi")
            val now = System.currentTimeMillis()
            val stops = result.pois.orEmpty().mapNotNull { it.busStop(network, now) }.distinctBy { it.key }
            val rows = app.stationAddressStore().withAddresses(stops).map { StationInfo(it, emptyList()) }
            return@request StationPage(rows, rows.isNotEmpty() && page * query.pageSize < result.count)
        }
        val query = BusStationQuery(keyword, city.label)
        query.pageNumber = page
        val result = BusStationSearch(app, query).searchBusStation() ?: invalidLine()
        val now = System.currentTimeMillis()
        val raw = result.busStations.orEmpty()
        val stations = raw.mapNotNull { item ->
            val routes = item.busLineItems.orEmpty().mapNotNull {
                lineSummary(city, it.busLineId, it.busLineName, it.originatingStation, it.terminalStation, now)
            }
            stationInfo(city, item.busStationId, item.busStationName, item.latLonPoint?.point(), routes, now)
        }.distinctBy { it.stop.key }
        if (raw.isNotEmpty() && stations.isEmpty()) invalidLine()
        val stops = app.stationAddressStore().withAddresses(stations.map { it.stop })
        StationPage(stations.mapIndexed { index, info -> info.copy(stop = stops[index]) },
            stations.isNotEmpty() && page < result.pageCount)
    }

    override suspend fun detail(route: BusRoute) = request {
        val city = City.entries.single { it.code == route.key.network.city }
        val query = BusLineQuery(route.key.id, BusLineQuery.SearchType.BY_LINE_ID, city.label)
        query.extensions = "all"
        val line = BusLineSearch(app, query).searchBusLine()?.busLines
            ?.singleOrNull { it.busLineId == route.key.id } ?: invalidLine()
        line.toGeometry(route, System.currentTimeMillis())
    }

    private suspend fun <T> request(block: () -> T): T = withContext(Dispatchers.IO) {
        try {
            prepareSearch(app)
            block()
        } catch (e: AMapException) {
            throw LineFailure(lineIssue(e.errorCode), e.errorCode)
        } catch (_: LinkageError) {
            throw LineFailure(LineIssue.SERVICE)
        }
    }
}

internal fun lineSummary(
    city: City, id: String?, name: String?, start: String?, end: String?, timestamp: Long,
): BusRoute? {
    if (id.isNullOrBlank() || name.isNullOrBlank()) return null
    val origin = start?.trim()?.takeIf { it.isNotEmpty() }
    val destination = end?.trim()?.takeIf { it.isNotEmpty() }
    // Preserve supplier IDs even when opposite directions have different IDs.
    val direction = if (origin != null && destination != null) "$origin → $destination" else name.trim()
    return BusRoute(
        key = RouteKey(Network(city.code, "amap"), id.trim(), direction),
        name = name.trim(),
        origin = origin,
        destination = destination,
        updatedAt = timestamp,
    )
}

internal fun lineIssue(code: Int) = when (code) {
    CODE_AMAP_SIGNATURE_ERROR, CODE_AMAP_INVALID_USER_KEY, CODE_AMAP_INVALID_USER_SCODE,
    CODE_AMAP_USERKEY_PLAT_NOMATCH, CODE_AMAP_INSUFFICIENT_PRIVILEGES,
    CODE_AMAP_USER_KEY_RECYCLED -> LineIssue.AUTH
    CODE_AMAP_DAILY_QUERY_OVER_LIMIT, CODE_AMAP_ACCESS_TOO_FREQUENT,
    CODE_AMAP_IP_QUERY_OVER_LIMIT -> LineIssue.LIMIT
    CODE_AMAP_CLIENT_NETWORK_EXCEPTION, CODE_AMAP_CLIENT_SOCKET_TIMEOUT_EXCEPTION,
    CODE_AMAP_ENGINE_CONNECT_TIMEOUT, CODE_AMAP_ENGINE_RETURN_TIMEOUT -> LineIssue.NETWORK
    else -> LineIssue.SERVICE
}

internal fun prepareSearch(app: Context) {
    ServiceSettings.updatePrivacyShow(app, true, true)
    ServiceSettings.updatePrivacyAgree(app, true)
    ServiceSettings.getInstance().apply {
        setConnectionTimeOut(8_000)
        setSoTimeOut(12_000)
    }
}
