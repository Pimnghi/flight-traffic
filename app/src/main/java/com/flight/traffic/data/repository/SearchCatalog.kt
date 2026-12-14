package com.flight.traffic.data.repository

import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.TransitRepository

class SearchCatalog(
    private val repository: TransitRepository,
    val network: Network,
    val demo: Boolean,
) {
    private var initialized = false

    // Called serially by SearchViewModel. Demo records live in a separate database.
    suspend fun search(kind: SearchKind, keyword: String): List<SearchResult> {
        if (demo && !initialized) {
            seedDemo()
            initialized = true
        }
        return when (kind) {
            SearchKind.ROUTE -> repository.searchRoutes(network, keyword).map { route ->
                SearchResult(
                    route.name,
                    listOfNotNull(route.origin, route.destination).joinToString(" → ")
                        .ifBlank { route.key.direction },
                )
            }
            SearchKind.STOP -> repository.searchStops(network, keyword).map { stop ->
                SearchResult(stop.name, repository.routesAt(stop.key).map { it.name }.distinct().joinToString("、"))
            }
        }
    }

    private suspend fun seedDemo() {
        val stops = listOf("示例广场", "测试站", "示例公园").mapIndexed { index, name ->
            BusStop(StopKey(network, "stop-$index"), name, 1)
        }
        for ((direction, ordered) in listOf("out" to stops, "back" to stops.reversed())) {
            val route = BusRoute(
                key = RouteKey(network, "demo-1", direction),
                name = "示例 1 路",
                number = "1",
                origin = ordered.first().name,
                destination = ordered.last().name,
                updatedAt = 1,
            )
            repository.saveRoute(RouteDetail(route, ordered))
        }
    }
}

data class SearchResult(val title: String, val subtitle: String)
