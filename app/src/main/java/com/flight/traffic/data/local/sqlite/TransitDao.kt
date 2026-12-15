package com.flight.traffic.data.local.sqlite

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.core.content.contentValuesOf
import androidx.core.database.sqlite.transaction
import com.flight.traffic.domain.model.*

internal class TransitDao(private val db: SQLiteDatabase) {
    private val scope = "city=? AND source=?"
    private val routeWhere = "$scope AND route_id=? AND direction=?"
    private val stopWhere = "$scope AND stop_id=?"

    private fun Network.args() = arrayOf(city, source)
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
        if (previous.isNotEmpty() && previous.first() > updatedAt) return false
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

    fun saveRoute(detail: RouteDetail) = db.transaction {
        val route = detail.route
        val key = route.key
        val values = key.values().apply {
            put("name", route.name)
            put("number", route.number)
            put("origin", route.origin)
            put("destination", route.destination)
            put("first_bus", route.firstBus)
            put("last_bus", route.lastBus)
            put("fare", route.fare)
        }
        if (!save("bus_routes", values, routeWhere, key.args(), route.updatedAt)) return@transaction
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
        """SELECT * FROM bus_routes WHERE $scope AND (instr(name,?)>0 OR instr(number,?)>0)
           ORDER BY name,route_id,direction""",
        network.args() + query + query,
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

    fun setFavorite(key: RouteKey, selected: Boolean) =
        favorite("favorite_routes", key.values(), routeWhere, key.args(), selected)

    fun setFavorite(key: StopKey, selected: Boolean) =
        favorite("favorite_stops", key.values(), stopWhere, key.args(), selected)

    fun favoriteRoutes(network: Network) = rows(
        """SELECT r.* FROM favorite_routes JOIN bus_routes r USING(city,source,route_id,direction)
           WHERE $scope ORDER BY created_at DESC,route_id,direction""",
        network.args(),
    ) { readRoute() }

    fun favoriteStops(network: Network) = rows(
        """SELECT s.* FROM favorite_stops JOIN bus_stops s USING(city,source,stop_id)
           WHERE $scope ORDER BY created_at DESC,stop_id""",
        network.args(),
    ) { readStop() }

    fun recordSearch(city: String, kind: SearchKind, keyword: String) {
        val values = contentValuesOf(
            "city" to city, "kind" to kind.name, "keyword" to keyword,
            "searched_at" to System.currentTimeMillis(),
        )
        db.replaceOrThrow("search_history", null, values)
    }

    fun history(city: String) = rows(
        "SELECT * FROM search_history WHERE city=? ORDER BY searched_at DESC,id DESC",
        arrayOf(city),
    ) { HistoryEntry(time("id"), SearchKind.valueOf(text("kind")), text("keyword"), time("searched_at")) }

    fun deleteHistory(city: String, id: Long) {
        db.delete("search_history", "city=? AND id=?", arrayOf(city, id.toString()))
    }

    fun clearHistory(city: String) {
        db.delete("search_history", "city=?", arrayOf(city))
    }
}
