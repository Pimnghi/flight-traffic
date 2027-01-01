package com.flight.traffic.data.local.sqlite

import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteStatement
import androidx.annotation.WorkerThread
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.repository.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class StationAddressStore(private val helper: DatabaseHelper) {
    private fun query() = helper.readableDatabase.compileStatement(
        "SELECT (SELECT address FROM amap_station_addresses WHERE latitude = ? AND longitude = ?)"
    )

    private fun SQLiteStatement.lookup(latitude: Double, longitude: Double): String? {
        bindDouble(1, latitude)
        bindDouble(2, longitude)
        return simpleQueryForString()
    }

    @WorkerThread
    fun withAddresses(stops: List<BusStop>): List<BusStop> {
        if (stops.isEmpty()) return stops
        return try {
            query().use { statement ->
                stops.map { stop ->
                    if (stop.latitude == null || stop.longitude == null) stop
                    else statement.lookup(stop.latitude, stop.longitude)?.let { stop.copy(address = it) } ?: stop
                }
            }
        } catch (_: SQLiteException) {
            stops
        }
    }

    suspend fun read(point: GeoPoint): String? = withContext(Dispatchers.IO) {
        try {
            query().use { it.lookup(point.latitude, point.longitude) }
        } catch (_: SQLiteException) {
            null
        }
    }

    suspend fun resolve(point: GeoPoint, fetch: suspend () -> String?): String? = withContext(Dispatchers.IO) {
        read(point)?.let { return@withContext it }

        val address = fetch()?.trim()?.takeIf { it.isNotEmpty() } ?: return@withContext null
        try {
            helper.writableDatabase.execSQL(
                "INSERT OR IGNORE INTO amap_station_addresses(latitude, longitude, address) VALUES (?, ?, ?)",
                arrayOf(point.latitude, point.longitude, address),
            )
        } catch (_: SQLiteException) {
            // Keep the current result usable even if the device cannot persist it.
        }
        address
    }
}
