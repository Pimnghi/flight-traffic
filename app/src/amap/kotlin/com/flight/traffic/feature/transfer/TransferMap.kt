package com.flight.traffic.feature.transfer

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.*
import com.flight.traffic.domain.repository.GeoPoint
import com.flight.traffic.domain.repository.TransitPlan
import com.flight.traffic.feature.home.BusOverlay
import com.flight.traffic.feature.home.BusOverlay.Node
import com.flight.traffic.feature.home.CityMap

private fun GeoPoint.latLng() = LatLng(latitude, longitude)

@Composable
internal fun TransferMap(plan: TransitPlan) {
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    key(plan, attempt) {
        val start = plan.segments.first().points.first().latLng()
        val camera = remember { mutableStateOf(CameraPosition(start, 13f, 0f, 0f)) }
        Box(Modifier.fillMaxSize()) {
            CityMap(camera, inSheet = true, onReady = { map ->
                val overlay = BusOverlay(map, context)
                val bounds = LatLngBounds.builder()
                plan.segments.forEachIndexed { index, segment ->
                    val points = segment.points.map { it.latLng() }
                    points.forEach { bounds.include(it) }
                    overlay.path(points, segment.walking)
                    if (segment.walking && index > 0 && !plan.segments[index - 1].walking) {
                        points.firstOrNull()?.let { overlay.marker(it, "步行", Node.WALK) }
                    }
                }
                fun pin(point: GeoPoint?, label: String) {
                    if (point == null) return
                    bounds.include(point.latLng())
                    overlay.marker(point.latLng(), label, Node.BUS)
                }
                plan.legs.forEachIndexed { index, leg ->
                    pin(leg.from, "${index + 1} · ${leg.board} 上车")
                    pin(leg.to, "${index + 1} · ${leg.alight} 下车")
                }
                overlay.marker(start, "起点 · ${plan.origin}", Node.START)
                plan.segments.last().points.lastOrNull()?.let {
                    overlay.marker(it.latLng(), "终点 · ${plan.destination}", Node.END)
                }
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 64))
            }) { attempt++ }
        }
    }
}
