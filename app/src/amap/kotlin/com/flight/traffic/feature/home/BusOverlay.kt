package com.flight.traffic.feature.home

import android.content.Context
import androidx.core.graphics.drawable.toBitmap
import com.amap.api.maps.AMap
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.PolylineOptions
import com.flight.traffic.R

// Kotlin adaptation of BusLineOverlay, BusRouteOverlay and RouteOverlay from
// https://a.amap.com/lbs/static/zip/AMap_Android_Demo.zip with Material Symbols markers.
// Use the application's geometry so saved plans do not require a legacy BusPath.
internal class BusOverlay(private val map: AMap, private val context: Context) {
    enum class Node(val icon: Int) {
        START(R.drawable.map_trip_origin),
        END(R.drawable.map_flag),
        BUS(R.drawable.map_directions_bus),
        WALK(R.drawable.map_directions_walk),
        LOCATION(R.drawable.map_my_location),
    }

    private val icons = mutableMapOf<Node, com.amap.api.maps.model.BitmapDescriptor>()

    fun path(points: List<LatLng>, walking: Boolean = false) {
        if (points.size < 2) return
        map.addPolyline(
            PolylineOptions().addAll(points).width(18f)
                .color(if (walking) 0xFF6DB74D.toInt() else 0xFF537EDC.toInt())
                .setDottedLine(walking),
        )
    }

    fun marker(point: LatLng, title: String, node: Node): Marker? {
        val icon = icons.getOrPut(node) {
            BitmapDescriptorFactory.fromBitmap(checkNotNull(context.getDrawable(node.icon)).toBitmap())
        }
        val options = MarkerOptions().position(point).title(title).icon(icon).anchor(0.5f, 0.5f)
        if (node == Node.START || node == Node.END) options.zIndex(1f)
        return map.addMarker(options)
    }
}
