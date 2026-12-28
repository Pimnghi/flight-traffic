package com.flight.traffic.feature.home

import com.flight.traffic.domain.model.routeDisplayName
import com.flight.traffic.domain.model.routeOptions
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS
import androidx.compose.foundation.layout.*
import com.flight.traffic.domain.model.duplicateNames
import com.flight.traffic.domain.model.regionHint
import com.flight.traffic.domain.model.sameTerminus
import com.flight.traffic.domain.model.RouteKey
import com.flight.traffic.domain.model.StopKey
import com.flight.traffic.domain.model.TransitKey
import com.flight.traffic.domain.repository.TransitRepository
import com.flight.traffic.feature.search.SearchActions
import com.flight.traffic.feature.search.SearchViewModel
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.res.stringResource
import com.flight.traffic.R
import com.flight.traffic.ui.TransitCard
import com.flight.traffic.ui.StationAddressState
import com.flight.traffic.core.location.canLocate
import com.flight.traffic.core.location.supportsLocation
import com.flight.traffic.data.remote.amap.AmapNearby
import com.flight.traffic.data.remote.amap.StationAddresses
import com.flight.traffic.domain.repository.GeoPoint
import com.flight.traffic.domain.repository.NearbyStatus
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import com.flight.traffic.ui.TrafficHeader
import com.flight.traffic.ui.LoadingPage
import com.flight.traffic.ui.SecondaryContentPadding
import com.flight.traffic.feature.navigation.SlidingPageDialog
import com.flight.traffic.ui.TrafficStatus
import com.flight.traffic.ui.SecondaryLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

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
    return remember(app, repository, history) {
        object : SearchActions {
            override val stationAddress: (suspend (GeoPoint) -> String?)? =
                if (BuildConfig.HAS_MAP_KEY) StationAddresses(app)::lookup else null

            @Composable
            override fun InlineResults(kind: SearchMode, keyword: String, request: Int) {
                val model = viewModel(key = "inline-$kind") {
                    LineViewModel(AmapLineSearch(app), repository, kind, history::recordViewed)
                }
                DisposableEffect(model, keyword, request) {
                    model.open(keyword, localOnly = !BuildConfig.HAS_MAP_KEY)
                    onDispose { model.close() }
                }
                OnlineDialogs(model, kind, stationAddress = stationAddress, inlineResults = true)
            }

            @Composable
            override fun SavedPage(key: TransitKey, onBack: () -> Unit) {
                val kind = if (key is RouteKey) SearchMode.ROUTE else SearchMode.STOP
                val model = viewModel {
                    LineViewModel(AmapLineSearch(app), repository, kind).apply { openSaved(key) }
                }
                OnlineDialogs(model, kind, onBack, stationAddress)
            }
        }
    }
}

private data class SearchPage(
    val line: SelectedLine?,
    val station: SelectedStation?,
    val parentDepth: Int,
) {
    val depth = parentDepth + (if (line != null) 1 else 0) + (if (station != null) 1 else 0)

    fun back(model: LineViewModel, exit: () -> Unit): () -> Unit = when {
        line != null -> model::back
        station != null -> model::leaveStation
        else -> exit
    }
}

@Composable
internal fun OnlineDialogs(
    model: LineViewModel,
    mode: SearchMode,
    onBack: (() -> Unit)? = null,
    stationAddress: (suspend (GeoPoint) -> String?)? = null,
    inlineResults: Boolean = false,
) {
    val station by model.station.collectAsStateWithLifecycle()
    val selected by model.detail.collectAsStateWithLifecycle()
    val state by model.state.collectAsStateWithLifecycle()
    val results = (state as? LineState.Query)?.result as? StationPage
    val addresses = remember(stationAddress, (state as? LineState.Query)?.keyword) {
        stationAddress?.let { StationAddressState(it) }
    }
    var needsDistance by remember(model) { mutableStateOf(false) }
    LaunchedEffect(results) {
        if (results?.stations?.any { it.stop.latitude != null } == true) needsDistance = true
    }
    val center = if (addresses != null && needsDistance) searchLocation() else null
    when (val current = state) {
        LineState.Closed -> Unit
        is LineState.Query -> key(current.keyword) {
            val scroll = rememberLazyListState()
            val page = SearchPage(selected, station, model.parentDepth)
            val stationLists = remember { mutableMapOf<Pair<Int, StopKey>, LazyListState>() }
            val render: @Composable (SearchPage, () -> Unit) -> Unit = { screen, back ->
                when {
                    screen.line != null -> OnlineDetail(screen.line, model, screen.station != null, back)
                    screen.station != null -> {
                        val id = screen.depth to screen.station.info.stop.key
                        OnlineStation(screen.station, model, stationLists.getOrPut(id) { LazyListState() }, addresses, back)
                    }
                    else -> Box(Modifier.navigationBarsPadding()) {
                        LineResults(current, model, scroll, back, addresses, center)
                    }
                }
            }
            // A saved detail is the root page, including while its cache is loading.
            if (inlineResults) {
                LineResults(current, model, scroll, model::close, addresses, center, embedded = true)
            }
            if (!inlineResults || page.depth > 0) {
                val rootDepth = if (current.direct || inlineResults) 1 else 0
                val nestedBack = if (page.depth > rootDepth) page.back(model, model::close) else null
                val pages: @Composable (() -> Unit) -> Unit = { exit ->
                    AnimatedContent(
                        targetState = page,
                        modifier = Modifier.fillMaxSize(),
                        contentKey = { it.depth.coerceAtLeast(rootDepth) },
                        transitionSpec = {
                            val direction = if (targetState.depth > initialState.depth) 1 else -1
                            slideInHorizontally(tween(PAGE_SLIDE_MS)) { it * direction } togetherWith
                                slideOutHorizontally(tween(PAGE_SLIDE_MS)) { -it * direction }
                        },
                        label = "SearchDetails",
                    ) { screen ->
                        render(screen, if (screen.depth > rootDepth) screen.back(model, exit) else exit)
                    }
                }
                if (onBack == null) {
                    val dismiss = if (inlineResults) page.back(model, model::close) else model::close
                    SlidingPageDialog(dismiss, onNestedBack = nestedBack) { close ->
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                            val sides = WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(sides))) { pages(close) }
                        }
                    }
                } else {
                    BackHandler(enabled = nestedBack != null, onBack = nestedBack ?: onBack)
                    pages(onBack)
                }
            }
        }
    }
}

@Composable
private fun searchLocation(): GeoPoint? {
    val app = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var center by remember { mutableStateOf<GeoPoint?>(null) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            center = null
            if (app.canLocate() && app.supportsLocation()) {
                try {
                    val fix = AmapNearby(app).locate() as? NearbyStatus.Ready
                    if (app.canLocate()) center = fix?.center
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Distance is optional. Keep the station list usable without a fix.
                }
            }
        }
    }
    return center
}

@Composable
private fun LineResults(
    query: LineState.Query,
    model: LineViewModel,
    scroll: LazyListState,
    onBack: () -> Unit,
    addresses: StationAddressState?,
    center: GeoPoint?,
    embedded: Boolean = false,
) {
    val failure = query.failure
    val result = query.result
    val duplicates = remember(result) {
        (result as? StationPage)?.stations.orEmpty().map { it.stop }.duplicateNames()
    }
    val ordered = remember(result, query.keyword) {
        (result as? LinePage)?.routes.orEmpty().sortedByDescending { it.name.matchesLineQuery(query.keyword) }.routeOptions()
    }
    val loading = result == null && failure == null && !query.cacheFailed
    LoadingPage(loading, header = {
        if (!embedded) when (query.savedKey) {
            is RouteKey -> TrafficHeader(stringResource(R.string.line_detail), onBack)
            is StopKey -> TrafficHeader(stringResource(R.string.station_detail), onBack)
            null -> TrafficHeader(stringResource(R.string.search_results), onBack, "返回搜索页")
        }
    }) {
        SecondaryLazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().weight(1f),
            state = scroll,
            underHeader = !embedded,
            contentPadding = SecondaryContentPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (failure != null) item { TrafficStatus(failure.description(), Modifier.testTag("lineFailure"), error = true) }
            if (query.local && result != null) item { Text("本地缓存 · 仅含已保存的公交数据") }
            when {
                query.local && (result is StationPage && result.stations.isEmpty() ||
                    result is LinePage && result.routes.isEmpty()) -> item { TrafficStatus("本机暂无匹配的缓存") }
                query.cacheFailed -> item { TrafficStatus("无法读取本地缓存", error = true) }
                result == null -> Unit
                result is StationPage -> {
                    if (result.stations.isEmpty()) item { TrafficStatus("未找到匹配站点，请尝试其他站名") }
                    items(result.stations) { info ->
                        StationRow(info, info.stop.name in duplicates, addresses, center) { model.viewResult(info) }
                    }
                }
                result is LinePage && result.routes.isEmpty() -> item {
                    TrafficStatus("未找到匹配线路，请尝试其他编号或名称", Modifier.testTag("lineFailure"))
                }
                result is LinePage -> items(ordered) { option ->
                    val route = option.route
                    TransitCard(
                        name = route.name.routeDisplayName(),
                        route = true,
                        direction = if (option.reverse != null) option.label else
                            "${route.origin ?: "起点未知"} → ${route.destination ?: "终点未知"}",
                        onClick = { model.viewResult(route) },
                    )
                }
            }
            if (result?.hasNext == true) item {
                if (query.appendFailure != null) {
                    TrafficStatus(query.appendFailure.description(), error = true, onRetry = model::loadMore)
                } else {
                    LaunchedEffect(query.page) { model.loadMore() }
                    Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
        if (query.cacheFailed || failure != null) FlowRow(Modifier.padding(horizontal = 16.dp)) {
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
        }
    }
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
