package com.flight.traffic.feature.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import com.flight.traffic.domain.model.duplicateNames
import com.flight.traffic.domain.model.regionHint
import com.flight.traffic.domain.model.sameTerminus
import com.flight.traffic.domain.model.RouteKey
import com.flight.traffic.domain.model.TransitKey
import com.flight.traffic.domain.repository.TransitRepository
import com.flight.traffic.feature.search.SearchActions
import com.flight.traffic.feature.search.SearchViewModel
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.res.stringResource
import com.flight.traffic.R
import com.flight.traffic.ui.TransitLabel
import com.flight.traffic.ui.TrafficStatus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flight.traffic.BuildConfig
import com.flight.traffic.data.remote.amap.AmapLineSearch
import com.flight.traffic.data.remote.amap.matchesLineQuery
import com.flight.traffic.domain.repository.LineIssue
import com.flight.traffic.domain.repository.LineFailure
import com.flight.traffic.domain.repository.StationPage
import com.flight.traffic.domain.repository.LinePage

@Composable

internal fun onlineSearch(repository: TransitRepository, history: SearchViewModel): SearchActions {
    val app = LocalContext.current.applicationContext
    val lines = viewModel(key = "online-routes") {
        LineViewModel(AmapLineSearch(app), repository, SearchMode.ROUTE, history::recordViewed)
    }
    val stops = viewModel(key = "online-stops") {
        LineViewModel(AmapLineSearch(app), repository, SearchMode.STOP, history::recordViewed)
    }
    OnlineDialogs(lines, SearchMode.ROUTE)
    OnlineDialogs(stops, SearchMode.STOP)
    return remember(lines, stops) {
        object : SearchActions {
            override fun submit(kind: SearchMode, keyword: String) {
                (if (kind == SearchMode.ROUTE) lines else stops).open(keyword)
            }

            override fun openSaved(key: TransitKey) {
                (if (key is RouteKey) lines else stops).openSaved(key)
            }
        }
    }
}

@Composable
internal fun OnlineDialogs(model: LineViewModel, mode: SearchMode) {
    val station by model.station.collectAsStateWithLifecycle()
    val selected by model.detail.collectAsStateWithLifecycle()
    val state by model.state.collectAsStateWithLifecycle()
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
                        Text("同意后，高德搜索 SDK 将接收珠海市及关键词「${current.keyword}」，查看详情时还会发送线路 ID 或站名，并可能收集设备和网络信息。站点、线路和站序缓存在本机。地图另行授权，无需定位。")
                        TextButton(onClick = {
                            linkFailed = runCatching { uri.openUri(POLICY) }.isFailure
                        }) { Text("高德地图开放平台隐私权政策") }
                        if (linkFailed) Text(POLICY)
                    } else Text("未配置高德 Android Key。")
                    if (model.recordsHistory) {
                        Text("本机保存查询词、类型和时间，可在全部记录中删除。")
                        TextButton(onClick = { model.load(current.keyword, 1, localOnly = true) }) {
                            Text("仅查本地缓存")
                        }
                    }
                }
            },
            confirmButton = {
                if (BuildConfig.HAS_MAP_KEY) Button(onClick = { model.load(current.keyword, 1) }) {
                    Text("同意并查询")
                }
            },
            dismissButton = { TextButton(onClick = model::close) { Text("取消") } },
        )
        is LineState.Query -> key(current.keyword, current.page) {
            // Keep the result position while a child dialog replaces the list.
            val scroll = rememberLazyListState()
            selected?.let { OnlineDetail(it, model) }
                ?: station?.let { OnlineStation(it, model) } ?: LineResults(current, model, mode, scroll)
        }
    }
}

@Composable
private fun LineResults(query: LineState.Query, model: LineViewModel, mode: SearchMode, scroll: LazyListState) {
    val failure = query.failure
    val result = query.result
    val duplicates = remember(result) {
        (result as? StationPage)?.stations.orEmpty().map { it.stop }.duplicateNames()
    }
    val ordered = remember(result, query.keyword) {
        (result as? LinePage)?.routes.orEmpty().sortedByDescending { it.name.matchesLineQuery(query.keyword) }
    }
    AlertDialog(
        onDismissRequest = model::close,
        title = { Text(if (mode == SearchMode.STOP) "珠海市 · 高德站点" else "珠海市 · 高德线路", maxLines = 1) },
        text = {
            LazyColumn(Modifier.fillMaxWidth(), state = scroll, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!query.direct) item { Text("「${query.keyword}」 · 第 ${query.page} 页") }
                if (ordered.isNotEmpty()) item {
                    Text(stringResource(R.string.region_scope),
                        style = MaterialTheme.typography.bodySmall)
                }
                if (failure != null) item { TrafficStatus(failure.description(), Modifier.testTag("lineFailure"), error = true) }
                if (query.local && result != null) item { Text("本地缓存 · 仅含已保存的公交数据") }
                when {
                    query.local && (result is StationPage && result.stations.isEmpty() ||
                        result is LinePage && result.routes.isEmpty()) -> item { TrafficStatus("本机暂无匹配的缓存") }
                    query.cacheFailed -> item { TrafficStatus("无法读取本地缓存", error = true) }
                    failure != null && result == null -> Unit
                    result == null -> item { TrafficStatus(stringResource(R.string.loading_search), loading = true) }
                    result is StationPage -> {
                        if (result.stations.isEmpty()) item { TrafficStatus("未找到匹配站点，请尝试其他站名") }
                        items(result.stations) { info ->
                            StationRow(info, info.stop.name in duplicates) { model.viewResult(info) }
                        }
                    }
                    result is LinePage && result.routes.isEmpty() -> item {
                        TrafficStatus("未找到匹配线路，请尝试其他编号或名称", Modifier.testTag("lineFailure"))
                    }
                    result is LinePage -> items(ordered) { route ->
                        HorizontalDivider()
                        TransitLabel(
                            R.drawable.ic_bus, route.name,
                            Modifier.fillMaxWidth().testTag("onlineRow").clickable { model.viewResult(route) }.padding(vertical = 8.dp),
                        ) {
                            val exact = route.name.matchesLineQuery(query.keyword)
                            if (route.regionHint) Text(stringResource(R.string.region_check), color = MaterialTheme.colorScheme.error)
                            val label = stringResource(if (exact) R.string.exact_match else R.string.related_match)
                            Text(
                                if (route.sameTerminus) stringResource(R.string.same_terminus_match, label) else label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text("${route.origin ?: "起点未知"} → ${route.destination ?: "终点未知"}", Modifier.testTag("onlineDirection"))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = model::close) { Text("关闭") } },
        dismissButton = {
            FlowRow {
                if (query.page > 1) TextButton(onClick = { model.load(query.keyword, query.page - 1) }) {
                    Text("上一页")
                }
                if (query.cacheFailed && failure == null) {
                    TextButton(onClick = {
                        query.savedKey?.let(model::openSaved)
                            ?: model.load(query.keyword, query.page, localOnly = true)
                    }) {
                        Text(stringResource(R.string.read_again))
                    }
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

internal fun LineFailure.description(): String {
    val message = when (issue) {
        LineIssue.AUTH -> "鉴权失败，请检查高德 Key、签名和搜索服务权限"
        LineIssue.LIMIT -> "查询频率或配额超限，请稍后再试"
        LineIssue.NETWORK -> "连接失败，请检查网络后重试"
        LineIssue.INVALID_DATA -> "高德返回的公交信息不完整"
        LineIssue.SERVICE -> "高德公交查询暂不可用"
    }
    return message + (code?.let { "（$it）" } ?: "")
}
