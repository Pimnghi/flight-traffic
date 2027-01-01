package com.flight.traffic.domain.model

data class Network(val city: String, val source: String) {
    init {
        require(city.isNotBlank() && source.isNotBlank())
    }
}

sealed interface TransitKey {
    val network: Network
    val id: String
}

data class RouteKey(override val network: Network, override val id: String, val direction: String) : TransitKey {
    init {
        require(id.isNotBlank() && direction.isNotBlank())
    }
}

data class StopKey(override val network: Network, override val id: String) : TransitKey {
    init {
        require(id.isNotBlank())
    }
}

data class BusRoute(
    val key: RouteKey,
    val name: String,
    val updatedAt: Long,
    val number: String? = null,
    val origin: String? = null,
    val destination: String? = null,
    val firstBus: String? = null,
    val lastBus: String? = null,
    val fare: String? = null,
)

data class BusStop(
    val key: StopKey,
    val name: String,
    val updatedAt: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val address: String? = null,
) {
    init {
        require((latitude == null) == (longitude == null))
        require(latitude == null || latitude in -90.0..90.0)
        require(longitude == null || longitude in -180.0..180.0)
    }
}

data class RouteDetail(val route: BusRoute, val stops: List<BusStop>) {
    init {
        require(stops.all { it.key.network == route.key.network })
    }
}

data class Favorites(
    val routes: List<BusRoute>,
    val stops: List<BusStop>,
    val reverseKeys: Map<RouteKey, RouteKey> = emptyMap(),
)

enum class SearchKind { ROUTE, STOP }

fun BusRoute.directionLabel(): String =
    when {
        sameTerminus -> "$origin · 首尾同站"
        !origin.isNullOrBlank() && !destination.isNullOrBlank() -> "$origin → $destination"
        !origin.isNullOrBlank() -> "起点 $origin"
        !destination.isNullOrBlank() -> "开往 $destination"
        else -> key.direction
    }

data class HistoryEntry(val id: Long, val kind: SearchKind, val keyword: String, val searchedAt: Long, val target: TransitKey? = null)
