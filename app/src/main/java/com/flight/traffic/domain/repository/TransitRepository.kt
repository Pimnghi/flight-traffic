package com.flight.traffic.domain.repository

import com.flight.traffic.domain.model.*

interface TransitRepository {
    suspend fun favoritePlans(network: Network): List<TransitPlan>
    suspend fun setPlanFavorite(network: Network, plan: TransitPlan, selected: Boolean)
    suspend fun cacheStats(network: Network): CacheStats
    suspend fun clearCache(network: Network, cleanup: Cleanup): Int
    suspend fun cachedStations(network: Network, keyword: String): List<StationInfo>
    /** Returns the persistent key, which may predate an endpoint rename. */
    suspend fun saveRoute(detail: RouteDetail): RouteKey
    suspend fun saveStop(stop: BusStop)
    suspend fun route(key: RouteKey): RouteDetail?
    suspend fun directions(key: RouteKey): List<BusRoute>
    suspend fun stop(key: StopKey): BusStop?
    suspend fun routesAt(key: StopKey): List<BusRoute>
    suspend fun searchRoutes(network: Network, keyword: String): List<BusRoute>
    suspend fun searchStops(network: Network, keyword: String): List<BusStop>
    suspend fun setFavorite(key: RouteKey, selected: Boolean, reverse: RouteKey? = null)
    suspend fun setFavorite(key: StopKey, selected: Boolean)
    suspend fun favorites(network: Network): Favorites
    suspend fun favoriteRoutes(network: Network): List<BusRoute>
    suspend fun favoriteStops(network: Network): List<BusStop>
    suspend fun recordSearch(city: String, kind: SearchKind, keyword: String, target: TransitKey? = null)
    suspend fun history(city: String, limit: Int? = null): List<HistoryEntry>
    suspend fun deleteHistory(city: String, id: Long)
    suspend fun clearHistory(city: String)
}
