package com.flight.traffic.data.local.sqlite

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.flight.traffic.domain.model.Network
import com.flight.traffic.domain.repository.*
import org.json.JSONArray
import org.json.JSONObject

internal class PlanFavorites(private val db: SQLiteDatabase) {
    fun set(network: Network, plan: TransitPlan, selected: Boolean) {
        if (!selected) {
            db.delete("favorite_plans", "city=? AND source=? AND itinerary=?",
                arrayOf(network.city, network.source, plan.itinerary))
            return
        }
        db.replaceOrThrow("favorite_plans", null, ContentValues().apply {
            put("city", network.city)
            put("source", network.source)
            put("itinerary", plan.itinerary)
            put("snapshot", plan.encode().toString())
            put("saved_at", System.currentTimeMillis())
        })
    }

    fun list(network: Network): List<TransitPlan> = db.rawQuery(
        "SELECT snapshot FROM favorite_plans WHERE city=? AND source=? ORDER BY saved_at DESC",
        arrayOf(network.city, network.source),
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(JSONObject(cursor.getString(0)).decode())
        }
    }
}

private fun GeoPoint.json() = JSONArray().put(latitude).put(longitude)
private fun JSONArray.point() = GeoPoint(getDouble(0), getDouble(1))

private fun TransitPlan.encode() = JSONObject().apply {
    put("origin", origin)
    put("destination", destination)
    put("minutes", minutes)
    put("meters", walkingMeters)
    put("walkAfter", walkAfter)
    put("legs", JSONArray(legs.map { leg ->
        JSONObject().put("line", leg.line).put("board", leg.board).put("alight", leg.alight)
            .put("from", leg.from?.json()).put("to", leg.to?.json()).put("walk", leg.walkBefore)
    }))
    put("segments", JSONArray(segments.map { segment ->
        JSONObject().put("walk", segment.walking).put("points", JSONArray(segment.points.map { it.json() }))
    }))
}

private fun JSONObject.decode(): TransitPlan {
    val legs = getJSONArray("legs")
    val segments = getJSONArray("segments")
    return TransitPlan(
        minutes = getInt("minutes"),
        walkingMeters = getInt("meters"),
        origin = getString("origin"),
        destination = getString("destination"),
        walkAfter = getBoolean("walkAfter"),
        legs = List(legs.length()) { i ->
            val leg = legs.getJSONObject(i)
            TransitLeg(
                leg.getString("line"), leg.getString("board"), leg.getString("alight"),
                leg.optJSONArray("from")?.point(), leg.optJSONArray("to")?.point(), leg.getBoolean("walk"),
            )
        },
        segments = List(segments.length()) { i ->
            val segment = segments.getJSONObject(i)
            val points = segment.getJSONArray("points")
            TransitSegment(segment.getBoolean("walk"), List(points.length()) { points.getJSONArray(it).point() })
        },
    )
}
