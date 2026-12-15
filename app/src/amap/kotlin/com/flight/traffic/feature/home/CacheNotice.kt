package com.flight.traffic.feature.home

import android.text.format.DateFormat
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flight.traffic.BuildConfig
import com.flight.traffic.domain.model.CachePolicy
import com.flight.traffic.feature.navigation.LocalOnlineFavorites

@Composable
internal fun CacheNotice(model: LineViewModel, updatedAt: Long) {
    val refresh by model.refresh.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }
    val favorites = LocalOnlineFavorites.current
    LaunchedEffect(updatedAt) { favorites?.reload() }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("本地缓存 · ${DateFormat.format("yyyy-MM-dd HH:mm", updatedAt)}",
                style = MaterialTheme.typography.bodySmall)
            if (CachePolicy.stale(updatedAt)) {
                Text("缓存时间较早或异常，建议更新", color = MaterialTheme.colorScheme.error)
            }
            if (refresh.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            refresh.message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (BuildConfig.HAS_MAP_KEY) {
            TextButton(enabled = !refresh.busy, onClick = { confirm = true }) { Text("更新缓存") }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("联网更新公交数据？") },
        text = {
            val uri = LocalUriHandler.current
            var failed by remember { mutableStateOf(false) }
            Column {
                Text("高德搜索 SDK 将接收城市、线路 ID 或站名，可能收集设备和网络信息。更新不会产生搜索历史。")
                TextButton(onClick = { failed = runCatching { uri.openUri(POLICY) }.isFailure }) {
                    Text("高德隐私政策")
                }
                if (failed) Text("请用浏览器打开 $POLICY")
            }
        },
        confirmButton = { Button(onClick = { confirm = false; model.refreshDetail() }) { Text("同意并更新") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("取消") } },
    )
}
