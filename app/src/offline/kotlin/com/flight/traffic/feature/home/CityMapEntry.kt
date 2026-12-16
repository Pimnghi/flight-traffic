package com.flight.traffic.feature.home

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
internal fun CityMapEntry(close: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text("珠海市 · 在线地图") },
        text = { Text("当前版本不含在线地图，请使用已配置高德服务的版本。") },
        confirmButton = { TextButton(onClick = close) { Text("返回") } },
    )
}
