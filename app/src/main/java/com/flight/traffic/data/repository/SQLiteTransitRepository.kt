package com.flight.traffic.data.repository

import android.content.Context
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.local.sqlite.TransitDao
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.TransitRepository
import com.flight.traffic.domain.repository.TransitPlan
import com.flight.traffic.data.local.sqlite.PlanFavorites
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SQLiteTransitRepository internal constructor(
    private val helper: DatabaseHelper,
) : TransitRepository {
    constructor(context: Context) : this(DatabaseHelper(context))

    override suspend fun favoritePlans(network: Network) = withContext(Dispatchers.IO) {
        PlanFavorites(helper.readableDatabase).list(network)
    }

    override suspend fun setPlanFavorite(network: Network, plan: TransitPlan, selected: Boolean) =
        withContext(Dispatchers.IO) { PlanFavorites(helper.writableDatabase).set(network, plan, selected) }

    private suspend fun <T> access(block: TransitDao.() -> T): T = withContext(Dispatchers.IO) {
        TransitDao(helper.writableDatabase).block()
    }

    override suspend fun saveRoute(detail: RouteDetail) =
        access { saveRoute(detail) }

    override suspend fun cacheStats(network: Network) = access { cacheStats(network) }

    override suspend fun clearCache(network: Network, cleanup: Cleanup) =
        access { clearCache(network, cleanup) }

    override suspend fun cachedStations(network: Network, keyword: String) = access {
        require(keyword.isNotBlank())
        cachedStations(network, keyword.trim())
    }

    override suspend fun saveStop(stop: BusStop) =
        access { saveStop(stop) }

    override suspend fun route(key: RouteKey): RouteDetail? =
        access { route(key) }

    override suspend fun stop(key: StopKey): BusStop? =
        access { stop(key) }

    override suspend fun directions(key: RouteKey): List<BusRoute> =
        access { directions(key) }

    override suspend fun routesAt(key: StopKey): List<BusRoute> =
        access { routesAt(key) }

    override suspend fun searchRoutes(network: Network, keyword: String): List<BusRoute> = access {
        require(keyword.isNotBlank())
        searchRoutes(network, keyword.trim())
    }

    override suspend fun searchStops(network: Network, keyword: String): List<BusStop> = access {
        require(keyword.isNotBlank())
        searchStops(network, keyword.trim())
    }

    override suspend fun setFavorite(key: RouteKey, selected: Boolean, reverse: RouteKey?) =
        access { setFavorite(key, selected, reverse) }

    override suspend fun setFavorite(key: StopKey, selected: Boolean) =
        access { setFavorite(key, selected) }

    override suspend fun favorites(network: Network): Favorites = access { favorites(network) }

    override suspend fun favoriteRoutes(network: Network): List<BusRoute> =
        access { favoriteRoutes(network) }

    override suspend fun favoriteStops(network: Network): List<BusStop> =
        access { favoriteStops(network) }

    override suspend fun recordSearch(city: String, kind: SearchKind, keyword: String, target: TransitKey?) = access {
        require(keyword.isNotBlank())
        require(city.isNotBlank())
        require(target == null || (target.network.city == city && (target is RouteKey) == (kind == SearchKind.ROUTE)))
        recordSearch(city, kind, keyword.trim(), target)
    }

    override suspend fun history(city: String, limit: Int?): List<HistoryEntry> =
        access { history(city, limit) }

    override suspend fun deleteHistory(city: String, id: Long) =
        access { deleteHistory(city, id) }

    override suspend fun clearHistory(city: String) =
        access { clearHistory(city) }
}
