package com.flight.traffic.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flight.traffic.ui.TrafficHeader

@Composable
internal fun CityMapEntry(close: () -> Unit) {
    Column {
        TrafficHeader("珠海市 · 在线地图", close)
        Text("当前版本不含在线地图，请使用已配置高德服务的版本。", Modifier.padding(16.dp))
    }
}
