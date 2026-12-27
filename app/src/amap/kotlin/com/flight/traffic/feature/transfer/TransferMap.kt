package com.flight.traffic.feature.transfer

import androidx.compose.ui.platform.LocalContext
import com.flight.traffic.feature.home.stopMarkerIcon
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.*
import com.flight.traffic.domain.repository.GeoPoint
import com.flight.traffic.domain.repository.TransitPlan
import com.flight.traffic.feature.home.CityMap

private fun GeoPoint.latLng() = LatLng(latitude, longitude)

@Composable
internal fun TransferMap(plan: TransitPlan) {
    var attempt by remember { mutableIntStateOf(0) }
    key(plan, attempt) {
        val start = plan.segments.first().points.first().latLng()
        val camera = remember { mutableStateOf(CameraPosition(start, 13f, 0f, 0f)) }
        Box(Modifier.fillMaxSize()) {
            val context = LocalContext.current
            CityMap(camera, inSheet = true, onReady = { map ->
                val stopIcon = stopMarkerIcon(context)
                val bounds = LatLngBounds.builder()
                plan.segments.forEach { segment ->
                    val points = segment.points.map { it.latLng() }
                    points.forEach { bounds.include(it) }
                    map.addPolyline(PolylineOptions().addAll(points).width(12f)
                        .color(if (segment.walking) 0xFFF57C00.toInt() else 0xFF1565C0.toInt()))
                }
                fun pin(point: GeoPoint?, label: String) {
                    if (point == null) return
                    bounds.include(point.latLng())
                    map.addMarker(MarkerOptions().icon(stopIcon).position(point.latLng()).title(label))
                }
                plan.legs.forEachIndexed { index, leg ->
                    pin(leg.from, "${index + 1} · ${leg.board} 上车")
                    pin(leg.to, "${index + 1} · ${leg.alight} 下车")
                }
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 64))
            }) { attempt++ }
        }
    }
}
