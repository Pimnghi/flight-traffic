package com.flight.traffic.data.repository

import com.flight.traffic.domain.model.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.flight.traffic.domain.repository.TransitRepository

class SearchCatalog(
    private val repository: TransitRepository,
    val network: Network,
    val demo: Boolean,
) {
    private var initialized = false

    private val initLock = Mutex()

    suspend fun recentTarget(item: HistoryEntry): TransitKey? {
        item.target?.let { return it.takeIf { key -> key.network == network } }
        // Records written before v4 only have a label. Never guess between platforms.
        return try {
            search(item.kind, item.keyword).singleOrNull {
                when (item.kind) {
                    SearchKind.ROUTE -> it.title.routeDisplayName() == item.keyword.routeDisplayName()
                    SearchKind.STOP -> it.title == item.keyword
                }
            }?.key
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun stopById(id: String): BusStop? {
        prepare()
        return repository.stop(StopKey(network, id))
    }

    private suspend fun prepare() = initLock.withLock {
        if (demo && !initialized) {
            seedDemo()
            initialized = true
        }
    }

    suspend fun stops(keyword: String): List<BusStop> {
        prepare()
        if (keyword.isNotBlank()) return repository.searchStops(network, keyword.trim())
        if (!demo) return repository.favoriteStops(network)
        return demoStops()
    }

    suspend fun search(kind: SearchKind, keyword: String): List<SearchResult> {
        prepare()
        return when (kind) {
            SearchKind.ROUTE -> repository.searchRoutes(network, keyword)
                .sortedByDescending { demo && it.key.direction == "out" }
                .routeOptions().map { SearchResult(it.route.name, it.label, it.route.key) }
            SearchKind.STOP -> repository.cachedStations(network, keyword).map { (stop, routes) ->
                val lines = routes.map { it.name.routeDisplayName() }.distinct()
                SearchResult(stop.name, lines.joinToString("、"), stop.key)
            }
        }
    }

    private fun demoStops() = listOf("示例广场", "测试站", "示例公园").mapIndexed { index, name ->
        BusStop(StopKey(network, "stop-$index"), name, 1)
    }

    private suspend fun seedDemo() {
        val stops = demoStops()
        for ((direction, ordered) in listOf("out" to stops, "back" to stops.reversed())) {
            val route = BusRoute(
                key = RouteKey(network, "demo-1", direction),
                name = "示例 1 路",
                number = "1",
                origin = ordered.first().name,
                destination = ordered.last().name,
                firstBus = if (direction == "out") "06:00" else "06:30",
                lastBus = if (direction == "out") "22:00" else "22:30",
                fare = "2 元",
                updatedAt = 2,
            )
            repository.saveRoute(RouteDetail(route, ordered))
        }
    }
}

data class SearchResult(val title: String, val subtitle: String, val key: TransitKey)
