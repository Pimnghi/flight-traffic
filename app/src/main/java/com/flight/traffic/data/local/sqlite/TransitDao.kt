package com.flight.traffic.data.local.sqlite

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.core.content.contentValuesOf
import androidx.core.database.sqlite.transaction
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.StationInfo

internal class TransitDao(private val db: SQLiteDatabase) {
    private val scope = "city=? AND source=?"
    private val routeWhere = "$scope AND route_id=? AND direction=?"
    private val stopWhere = "$scope AND stop_id=?"

    private fun Network.args() = arrayOf(city, source)

    private val expired = "(updated_at <= ? OR updated_at > ?)"

    fun cacheStats(network: Network) = db.transaction {
        val now = System.currentTimeMillis()
        val args = arrayOf((now - CachePolicy.MAX_AGE_MS).toString(), now.toString()) + network.args()
        fun counts(table: String) = rows(
            "SELECT COUNT(*), COUNT(CASE WHEN $expired THEN 1 END) FROM $table WHERE $scope", args,
        ) { getInt(0) to getInt(1) }.single()
        val routes = counts("bus_routes")
        val stops = counts("bus_stops")
        CacheStats(routes.first, stops.first, routes.second + stops.second)
    }

    fun clearCache(network: Network, cleanup: Cleanup) = db.transaction {
        val now = System.currentTimeMillis()
        val byAge = cleanup == Cleanup.EXPIRED
        val filter = if (byAge) "$scope AND $expired" else scope
        val args = if (byAge) network.args() + (now - CachePolicy.MAX_AGE_MS).toString() + now.toString()
            else network.args()
        // Cascading the route deletion removes only its own station sequence.
        val routes = delete("bus_routes", """$filter AND NOT EXISTS (
            SELECT 1 FROM favorite_routes f WHERE f.city=bus_routes.city AND f.source=bus_routes.source
            AND f.route_id=bus_routes.route_id AND f.direction=bus_routes.direction)""", args)
        val stops = delete("bus_stops", """$filter AND NOT EXISTS (
            SELECT 1 FROM favorite_stops f WHERE f.city=bus_stops.city AND f.source=bus_stops.source
            AND f.stop_id=bus_stops.stop_id) AND NOT EXISTS (
            SELECT 1 FROM route_stops s WHERE s.city=bus_stops.city AND s.source=bus_stops.source
            AND s.stop_id=bus_stops.stop_id)""", args)
        routes + stops
    }

    fun cachedStations(network: Network, keyword: String) = db.transaction {
        val stops = searchStops(network, keyword)
        val lines = rows(
            """SELECT DISTINCT s.stop_id, r.* FROM bus_stops s
               JOIN route_stops rs USING(city,source,stop_id)
               JOIN bus_routes r USING(city,source,route_id,direction)
               WHERE s.city=? AND s.source=? AND instr(s.name,?)>0
               ORDER BY s.stop_id,r.name,r.route_id,r.direction""",
            network.args() + keyword,
        ) { text("stop_id") to readRoute() }.groupBy({ it.first }, { it.second })
        stops.map { StationInfo(it, lines[it.key.id].orEmpty()) }
    }
    private fun RouteKey.args() = network.args() + id + direction
    private fun StopKey.args() = network.args() + id
    private fun RouteKey.values() = contentValuesOf(
        "city" to network.city, "source" to network.source, "route_id" to id, "direction" to direction,
    )
    private fun StopKey.values() = contentValuesOf(
        "city" to network.city, "source" to network.source, "stop_id" to id,
    )

    private fun <T> rows(sql: String, args: Array<String>, read: Cursor.() -> T): List<T> =
        db.rawQuery(sql, args).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.read())
            }
        }

    private fun Cursor.text(column: String): String = getString(getColumnIndexOrThrow(column))
    private fun Cursor.optional(column: String): String? = getString(getColumnIndexOrThrow(column))
    private fun Cursor.time(column: String) = getLong(getColumnIndexOrThrow(column))
    private fun Cursor.coordinate(column: String): Double? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getDouble(index)
    }

    private fun Cursor.readRoute() = BusRoute(
        RouteKey(Network(text("city"), text("source")), text("route_id"), text("direction")),
        text("name"), time("updated_at"), optional("number"), optional("origin"),
        optional("destination"), optional("first_bus"), optional("last_bus"), optional("fare"),
    )

    private fun Cursor.readStop() = BusStop(
        StopKey(Network(text("city"), text("source")), text("stop_id")),
        text("name"), time("updated_at"), coordinate("latitude"), coordinate("longitude"),
    )

    // Only called inside a transaction. Keep parent rows intact for foreign keys.
    private fun save(
        table: String,
        values: ContentValues,
        where: String,
        args: Array<String>,
        updatedAt: Long,
    ): Boolean {
        val previous = rows("SELECT updated_at FROM $table WHERE $where", args) { getLong(0) }
        // A corrected device clock must not leave a future-dated snapshot locked.
        val existing = previous.firstOrNull()
        if (existing != null && existing > updatedAt && existing <= System.currentTimeMillis()) return false
        values.put("updated_at", updatedAt)
        if (previous.isEmpty()) db.insertOrThrow(table, null, values)
        else db.update(table, values, where, args)
        return true
    }

    private fun writeStop(stop: BusStop) {
        val values = stop.key.values().apply {
            put("name", stop.name)
            // A line response may omit coordinates available from a station query.
            if (stop.latitude != null) {
                put("latitude", stop.latitude)
                put("longitude", stop.longitude)
            }
        }
        save("bus_stops", values, stopWhere, stop.key.args(), stop.updatedAt)
    }

    fun saveStop(stop: BusStop) = db.transaction { writeStop(stop) }

    private fun persistentKey(detail: RouteDetail): RouteKey {
        val key = detail.route.key
        if (key.network.source != "amap" || detail.stops.size < 2) return key
        val candidates = directions(key)
        if (candidates.isEmpty() || candidates.any { it.key == key }) return key
        val incoming = detail.stops.map { it.key.id }
        if (incoming.distinct().size < 2) return key
        return candidates.singleOrNull { candidate ->
            if (candidate.origin != null && candidate.destination != null &&
                candidate.origin != candidate.destination &&
                candidate.origin == detail.route.destination && candidate.destination == detail.route.origin
            ) return@singleOrNull false
            val old = rows(
                "SELECT stop_id FROM route_stops WHERE $routeWhere ORDER BY position",
                candidate.key.args(),
            ) { getString(0) }
            // Allow renamed stops or a changed terminus, never infer identity from names alone.
            if (old == incoming) return@singleOrNull true
            if (old.size != incoming.size || old.size < 5) return@singleOrNull false
            val middle = old.subList(1, old.lastIndex)
            middle == incoming.subList(1, incoming.lastIndex) && middle.distinct().size >= 3 &&
                middle != middle.asReversed()
        }?.key ?: key
    }

    fun saveRoute(detail: RouteDetail): RouteKey = db.transaction {
        val route = detail.route
        val key = persistentKey(detail)
        val values = key.values().apply {
            put("name", route.name)
            put("number", route.number)
            put("origin", route.origin)
            put("destination", route.destination)
            put("first_bus", route.firstBus)
            put("last_bus", route.lastBus)
            put("fare", route.fare)
        }
        if (!save("bus_routes", values, routeWhere, key.args(), route.updatedAt)) return@transaction key
        delete("route_stops", routeWhere, key.args())
        compileStatement(
            "INSERT INTO route_stops(city,source,route_id,direction,position,stop_id) VALUES(?,?,?,?,?,?)",
        ).use { statement ->
            key.args().forEachIndexed { i, value -> statement.bindString(i + 1, value) }
            detail.stops.forEachIndexed { index, stop ->
                writeStop(stop)
                statement.bindLong(5, index.toLong())
                statement.bindString(6, stop.key.id)
                statement.executeInsert()
            }
        }
        key
    }

    fun route(key: RouteKey): RouteDetail? = db.transaction {
        val route = rows("SELECT * FROM bus_routes WHERE $routeWhere", key.args()) {
            readRoute()
        }.singleOrNull() ?: return@transaction null
        val stops = rows(
            """SELECT s.* FROM route_stops JOIN bus_stops s USING(city,source,stop_id)
               WHERE $routeWhere ORDER BY position""",
            key.args(),
        ) { readStop() }
        RouteDetail(route, stops)
    }

    fun stop(key: StopKey) = rows("SELECT * FROM bus_stops WHERE $stopWhere", key.args()) {
        readStop()
    }.singleOrNull()

    fun directions(key: RouteKey) = rows(
        "SELECT * FROM bus_routes WHERE $scope AND route_id=? ORDER BY direction",
        key.network.args() + key.id,
    ) { readRoute() }

    fun routesAt(key: StopKey) = rows(
        """SELECT DISTINCT r.* FROM route_stops JOIN bus_routes r USING(city,source,route_id,direction)
           WHERE $stopWhere ORDER BY name,route_id,direction""",
        key.args(),
    ) { readRoute() }

    fun searchRoutes(network: Network, query: String) = rows(
        """SELECT * FROM bus_routes WHERE $scope AND (instr(upper(name),?3)>0 OR instr(upper(number),?3)>0
           OR instr(replace(upper(name),' ',''),?3)>0)
           ORDER BY name,route_id,direction""",
        network.args() + query.routeKeyword().uppercase(),
    ) { readRoute() }

    fun searchStops(network: Network, query: String) = rows(
        "SELECT * FROM bus_stops WHERE $scope AND instr(name,?)>0 ORDER BY name,stop_id",
        network.args() + query,
    ) { readStop() }

    private fun favorite(
        table: String,
        values: ContentValues,
        where: String,
        args: Array<String>,
        selected: Boolean,
    ) {
        if (selected) {
            values.put("created_at", System.currentTimeMillis())
            db.insertWithOnConflict(table, null, values, SQLiteDatabase.CONFLICT_IGNORE)
        } else {
            db.delete(table, where, args)
        }
    }

    fun setFavorite(key: RouteKey, selected: Boolean, reverse: RouteKey?) = db.transaction {
        require(reverse == null || (key.network == reverse.network && key != reverse))
        val saved = savedRoutes(key.network)
        val owner = saved.reverseKeys.entries.firstOrNull { it.value == key }?.key
            ?: saved.routes.firstOrNull { it.key == reverse }?.key ?: key
        val other = if (owner != key) key else reverse ?: saved.reverseKeys[key]
        if (selected) {
            favorite("favorite_routes", owner.values(), routeWhere, owner.args(), true)
            if (other != null) {
                update("favorite_routes", contentValuesOf(
                    "reverse_id" to other.id, "reverse_direction" to other.direction,
                ), routeWhere, owner.args())
            }
        } else {
            delete("favorite_routes", routeWhere, owner.args())
        }
        // Older databases may have a favorite row for each direction.
        if (other != null) delete("favorite_routes", routeWhere, other.args())
        Unit
    }

    fun setFavorite(key: StopKey, selected: Boolean) =
        favorite("favorite_stops", key.values(), stopWhere, key.args(), selected)

    fun favorites(network: Network) = db.transaction {
        savedRoutes(network).copy(stops = favoriteStops(network))
    }

    fun favoriteRoutes(network: Network) = db.transaction { savedRoutes(network).routes }

    private fun savedRoutes(network: Network): Favorites {
        val paired = mutableMapOf<RouteKey, RouteKey>()
        val saved = rows(
            """SELECT r.*, f.reverse_id, f.reverse_direction FROM favorite_routes f
               JOIN bus_routes r USING(city,source,route_id,direction)
               WHERE $scope ORDER BY created_at DESC,route_id,direction""",
            network.args(),
        ) {
            val route = readRoute()
            val id = optional("reverse_id")
            val direction = optional("reverse_direction")
            if (id != null && direction != null) paired[route.key] = RouteKey(network, id, direction)
            route
        }
        // Infer legacy pairs only when the cached endpoints identify a unique opposite.
        if (saved.any { it.key !in paired && it.origin != null && it.destination != null && !it.sameTerminus }) {
            val routes = rows("SELECT * FROM bus_routes WHERE $scope", network.args()) { readRoute() }
            for ((route, reverse) in routes.routeOptions()) {
                if (reverse != null) {
                    paired.putIfAbsent(route.key, reverse.key)
                    paired.putIfAbsent(reverse.key, route.key)
                }
            }
        }
        val seen = mutableSetOf<RouteKey>()
        val visible = saved.filter { route ->
            if (!seen.add(route.key)) return@filter false
            paired[route.key]?.let(seen::add)
            true
        }
        return Favorites(visible, emptyList(), paired.filterKeys { key -> visible.any { it.key == key } })
    }

    fun favoriteStops(network: Network) = rows(
        """SELECT s.*, a.address FROM favorite_stops JOIN bus_stops s USING(city,source,stop_id)
           LEFT JOIN amap_station_addresses a ON s.source IN ('amap','amap-poi')
             AND a.latitude=s.latitude AND a.longitude=s.longitude
           WHERE $scope ORDER BY created_at DESC,stop_id""",
        network.args(),
    ) { readStop().copy(address = getString(getColumnIndexOrThrow("address"))) }

    fun recordSearch(city: String, kind: SearchKind, keyword: String, target: TransitKey?) {
        val values = contentValuesOf(
            "city" to city, "kind" to kind.name, "keyword" to keyword,
            "searched_at" to System.currentTimeMillis(),
            "source" to target?.network?.source,
            "target_id" to target?.id,
            "direction" to (target as? RouteKey)?.direction,
        )
        db.replaceOrThrow("search_history", null, values)
    }

    fun history(city: String, limit: Int?) = rows(
        "SELECT * FROM search_history WHERE city=? ORDER BY searched_at DESC,id DESC LIMIT ?",
        arrayOf(city, (limit ?: -1).toString()),
    ) {
        val kind = SearchKind.valueOf(text("kind"))
        val source = optional("source")
        val id = optional("target_id")
        val target = if (source == null || id == null) null else when (kind) {
            SearchKind.ROUTE -> RouteKey(Network(city, source), id, text("direction"))
            SearchKind.STOP -> StopKey(Network(city, source), id)
        }
        HistoryEntry(time("id"), kind, text("keyword"), time("searched_at"), target)
    }

    fun deleteHistory(city: String, id: Long) {
        db.delete("search_history", "city=? AND id=?", arrayOf(city, id.toString()))
    }

    fun clearHistory(city: String) {
        db.delete("search_history", "city=?", arrayOf(city))
    }
}
