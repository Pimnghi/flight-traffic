package com.flight.traffic.feature.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flight.traffic.BuildConfig
import com.flight.traffic.data.remote.amap.AmapLineSearch
import com.flight.traffic.domain.repository.LineIssue

@Composable
internal fun OnlineLines(input: String) {
    val app = LocalContext.current.applicationContext
    val model = viewModel { LineViewModel(AmapLineSearch(app)) }
    val state by model.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    OutlinedButton(
        onClick = {
            focus.clearFocus()
            model.open(input)
        },
        enabled = input.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
    ) { Text("高德在线查线路") }
    val uri = LocalUriHandler.current
    var linkFailed by remember { mutableStateOf(false) }
    when (val current = state) {
        LineState.Closed -> Unit
        is LineState.Consent -> AlertDialog(
            onDismissRequest = model::close,
            title = { Text("珠海市 · 高德公交查询") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (BuildConfig.HAS_MAP_KEY) {
                        Text("同意后，高德搜索 SDK 将接收珠海市及关键词「${current.keyword}」，并可能收集设备和网络信息。无需定位。本次在线查询不写入本地历史，拒绝后仍可使用本地查询。")
                        TextButton(onClick = {
                            linkFailed = runCatching { uri.openUri(POLICY) }.isFailure
                        }) { Text("高德地图开放平台隐私权政策") }
                        if (linkFailed) Text(POLICY)
                    } else Text("未配置高德 Android Key。")
                }
            },
            confirmButton = {
                if (BuildConfig.HAS_MAP_KEY) Button(onClick = { model.load(current.keyword, 1) }) {
                    Text("同意并查询")
                }
            },
            dismissButton = { TextButton(onClick = model::close) { Text("取消") } },
        )
        is LineState.Query -> LineResults(current, model)
    }
}

@Composable
private fun LineResults(query: LineState.Query, model: LineViewModel) {
    val failure = query.failure
    val result = query.result
    AlertDialog(
        onDismissRequest = model::close,
        title = { Text("珠海市 · 高德线路", maxLines = 1) },
        text = {
            LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("「${query.keyword}」 · 第 ${query.page} 页") }
                when {
                    failure != null -> item {
                        val message = when (failure.issue) {
                            LineIssue.AUTH -> "鉴权失败，请检查高德 Key、签名和搜索服务权限"
                            LineIssue.LIMIT -> "查询频率或配额超限，请稍后再试"
                            LineIssue.NETWORK -> "连接失败，请检查网络后重试"
                            LineIssue.INVALID_DATA -> "高德返回的线路信息不完整"
                            LineIssue.SERVICE -> "高德线路查询暂不可用"
                        }
                        Text(message + (failure.code?.let { "（$it）" } ?: ""), Modifier.testTag("lineFailure"))
                    }
                    result == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    result.routes.isEmpty() -> item { Text("未找到匹配线路，请尝试其他编号或名称", Modifier.testTag("lineFailure")) }
                    else -> items(result.routes) { route ->
                        HorizontalDivider()
                        Text(route.name, style = MaterialTheme.typography.titleMedium)
                        Text("${route.origin ?: "起点未知"} → ${route.destination ?: "终点未知"}", Modifier.testTag("onlineDirection"))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = model::close) { Text("关闭") } },
        dismissButton = {
            Row {
                if (query.page > 1) TextButton(onClick = { model.load(query.keyword, query.page - 1) }) {
                    Text("上一页")
                }
                if (failure != null) TextButton(onClick = { model.load(query.keyword, query.page) }) {
                    Text("重试")
                }
                if (result?.hasNext == true) TextButton(onClick = { model.load(query.keyword, query.page + 1) }) {
                    Text("下一页")
                }
            }
        },
    )
}
