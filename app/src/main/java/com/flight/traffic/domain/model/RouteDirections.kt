package com.flight.traffic.domain.model

internal data class RouteOption(val route: BusRoute, val reverse: BusRoute?) {
    val label: String
        get() = if (reverse == null) route.directionLabel() else "${route.origin} ↔ ${route.destination}"
}

private data class DirectionGroup(
    val network: Network,
    val name: String,
    val endpoints: Set<String>,
    val sharedId: String?,
)

private fun BusRoute.group(): DirectionGroup? {
    if (origin.isNullOrBlank() || destination.isNullOrBlank() || sameTerminus) return null
    // AMap uses separate line IDs. The local catalog uses one ID with two directions.
    return DirectionGroup(
        key.network, name.routeDisplayName().routeKeyword(), setOf(origin, destination),
        key.id.takeUnless { key.network.source == "amap" },
    )
}

private fun BusRoute.opposite(pair: List<BusRoute>): BusRoute? {
    if (pair.size != 2) return null
    return pair.singleOrNull {
        it.key != key && (key.network.source != "amap" || it.key.id != key.id) &&
            it.origin == destination && it.destination == origin
    }
}

internal fun BusRoute.reverseIn(routes: List<BusRoute>): BusRoute? {
    val group = group() ?: return null
    val candidates = routes.filter { it.group() == group } + this
    return opposite(candidates.distinctBy { it.key })
}

internal fun List<BusRoute>.routeOptions(): List<RouteOption> {
    val unique = distinctBy { it.key }
    val groups = unique.groupBy { it.group() }
    val consumed = mutableSetOf<RouteKey>()
    return unique.mapNotNull { route ->
        if (!consumed.add(route.key)) return@mapNotNull null
        val reverse = route.group()?.let { route.opposite(groups.getValue(it)) }
        if (reverse != null) consumed.add(reverse.key)
        RouteOption(route, reverse)
    }
}
