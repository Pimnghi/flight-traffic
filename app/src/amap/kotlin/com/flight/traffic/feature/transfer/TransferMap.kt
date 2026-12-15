package com.flight.traffic.feature.transfer

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.*
import com.flight.traffic.domain.repository.GeoPoint
import com.flight.traffic.domain.repository.TransitPlan
import com.flight.traffic.feature.home.CityMap

private fun GeoPoint.latLng() = LatLng(latitude, longitude)

@Composable
internal fun TransferMap(plan: TransitPlan, close: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row {
                    TextButton(onClick = close) { Text("返回方案") }
                    Text("蓝色乘车 · 橙色步行", Modifier.padding(14.dp))
                }
                key(attempt) {
                    val start = plan.segments.first().points.first().latLng()
                    val camera = remember { mutableStateOf(CameraPosition(start, 13f, 0f, 0f)) }
                    var ready by remember { mutableStateOf(false) }
                    Box(Modifier.fillMaxSize()) {
                        CityMap(camera, onReady = { map ->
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
                                map.addMarker(MarkerOptions().position(point.latLng()).title(label))
                            }
                            plan.legs.forEachIndexed { index, leg ->
                                pin(leg.from, "${index + 1} · ${leg.board} 上车")
                                pin(leg.to, "${index + 1} · ${leg.alight} 下车")
                            }
                            map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 64))
                            ready = true
                        }) { attempt++ }
                        if (ready) Surface(Modifier.padding(10.dp), shape = MaterialTheme.shapes.small) {
                            Text("换乘 ${plan.transfers} 次 · 预计 ${plan.minutes} 分钟",
                                Modifier.testTag("transferMap").padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}
