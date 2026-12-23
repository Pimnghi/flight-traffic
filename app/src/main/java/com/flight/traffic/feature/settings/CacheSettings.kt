package com.flight.traffic.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.flight.traffic.R
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.TransitRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class CacheState(
    val stats: CacheStats? = null,
    val busy: Boolean = false,
    val message: String? = null,
)

internal class CacheViewModel(
    private val repository: TransitRepository,
    private val network: Network,
) : ViewModel() {
    private val mutable = MutableStateFlow(CacheState())
    val state = mutable.asStateFlow()

    fun update(cleanup: Cleanup? = null) {
        if (mutable.value.busy) return
        mutable.value = CacheState(busy = true)
        viewModelScope.launch {
            var removed: Int? = null
            mutable.value = try {
                if (cleanup != null) removed = repository.clearCache(network, cleanup)
                CacheState(repository.cacheStats(network), message = removed?.let {
                    if (it == 0) "没有可清理的记录" else "已清理 $it 条线路或站点记录"
                })
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                CacheState(message = if (removed != null) "已清理 $removed 条，统计读取失败" else "缓存操作失败，请重试")
            }
        }
    }
}

@Composable
internal fun CacheSettings(model: CacheViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<Cleanup?>(null) }
    LaunchedEffect(model) { model.update() }
    SettingsGroup(R.string.settings_cache) {
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.stats?.let { stats ->
            Surface(shape = MaterialTheme.shapes.large) {
                Column {
                    SettingValueRow("线路数量", stats.routes.toString())
                    HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                    SettingValueRow("站点数量", stats.stops.toString())
                    HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                    SettingValueRow("需核对数量", stats.stale.toString())
                }
            }
            Text(
                "缓存满 ${CachePolicy.DAYS} 天提示更新，需核对数量含受保护记录。",
                Modifier.padding(horizontal = SettingsTextInset),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    state.stats?.let { stats ->
        Surface(shape = MaterialTheme.shapes.large) {
            Column {
                CleanupButton("清理过期缓存", stats.stale > 0) { pending = Cleanup.EXPIRED }
                HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                CleanupButton("清理未收藏缓存", stats.routes + stats.stops > 0) { pending = Cleanup.ALL_UNUSED }
            }
        }
    }
    state.message?.let { Text(it) }
    if (!state.busy && state.stats == null) TextButton(onClick = { model.update() }) { Text("重试") }
    pending?.let { cleanup ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(if (cleanup == Cleanup.EXPIRED) "清理过期缓存？" else "清理未收藏缓存？") },
            text = { Text("仅清理当前城市的公交数据。保留收藏、保留线路的沿途站点和搜索历史。清理后需联网重新获取已删除的内容。") },
            confirmButton = { TextButton(onClick = { pending = null; model.update(cleanup) }) { Text("确认清理") } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun CleanupButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val red = MaterialTheme.colorScheme.error
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = red, disabledContentColor = red.copy(alpha = 0.55f)),
    ) {
        Icon(painterResource(R.drawable.ic_trash), contentDescription = null, modifier = Modifier.size(SettingsIconSize))
        Spacer(Modifier.width(16.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    }
}
