package com.flight.traffic.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flight.traffic.domain.model.routeKeyword
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.model.BusRoute
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.data.repository.TransitSearch
import com.flight.traffic.domain.model.TransitKey
import com.flight.traffic.domain.model.RouteKey
import com.flight.traffic.domain.model.StopKey
import com.flight.traffic.data.remote.amap.reverseIn
import com.flight.traffic.domain.repository.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface LineState {
    data object Closed : LineState
    data class Query(
        val keyword: String,
        val page: Int,
        val result: TransitPage? = null,
        val failure: LineFailure? = null,
        val local: Boolean = false,
        val savedKey: TransitKey? = null,
        val cacheFailed: Boolean = false,
    ) : LineState {
        val direct get() = savedKey != null
    }
}

internal data class SelectedLine(
    val route: BusRoute,
    val reverse: BusRoute?,
    val data: LineGeometry? = null,
    val cached: Boolean = false,
    val offline: Boolean = false,
    val error: LineFailure? = null,
)

internal data class SelectedStation(
    val info: StationInfo,
    val loading: Boolean = true,
    val cached: Boolean = false,
    val incomplete: Boolean = false,
    val refreshed: Boolean = false,
)

internal data class RefreshState(val busy: Boolean = false, val message: String? = null)

internal class LineViewModel(
    private val source: LineSearch,
    private val cache: TransitRepository,
    private val mode: SearchMode,
    private val record: ((SearchMode, String) -> Unit)? = null,
) : ViewModel() {
    private val search = TransitSearch(source, cache, City.ZHUHAI)
    private val query get() = mutable.value as? LineState.Query
    val local get() = query?.local == true
    val direct get() = query?.direct == true
    private val currentStation = MutableStateFlow<SelectedStation?>(null)
    val station = currentStation.asStateFlow()
    private val parents = ArrayDeque<Pair<SelectedLine, SelectedStation?>>()
    private val refreshState = MutableStateFlow(RefreshState())
    val refresh = refreshState.asStateFlow()

    fun refreshDetail() {
        if (refreshState.value.busy) return
        val line = selection.value
        val station = currentStation.value
        if (line?.data == null && station == null) return
        refreshState.value = RefreshState(busy = true)
        job = viewModelScope.launch {
            refreshState.value = try {
                if (line != null) {
                    val data = source.detail(line.route)
                    if (data.detail.route.key != line.route.key || data.detail.stops.size < 2) {
                        throw LineFailure(LineIssue.INVALID_DATA)
                    }
                    cache.saveRoute(data.detail)
                    selection.value = line.copy(
                        route = data.detail.route, data = data, cached = true, offline = false, error = null,
                    )
                } else {
                    val previous = checkNotNull(station)
                    val stop = previous.info.stop
                    val keyword = stop.name.removeSuffix("(公交站)").removeSuffix("（公交站）")
                    val match = source.stations(City.ZHUHAI, keyword, 1).stations
                        .singleOrNull { it.stop.key == stop.key } ?: throw LineFailure(LineIssue.INVALID_DATA)
                    cache.saveStop(match.stop)
                    currentStation.value = previous.copy(
                        info = match, incomplete = false, cached = true, refreshed = true,
                    )
                }
                RefreshState(message = "已更新")
            } catch (e: CancellationException) {
                throw e
            } catch (e: LineFailure) {
                val reason = if (e.issue == LineIssue.INVALID_DATA) "未找到匹配的完整数据" else e.description()
                RefreshState(message = "$reason，已保留原缓存")
            } catch (_: Exception) {
                RefreshState(message = "更新失败，已保留原缓存")
            }
        }
    }

    private fun cancelRequest() {
        job?.cancel()
        refreshState.value = RefreshState()
    }

    // Each saved line may itself have been opened from a station.
    val parentDepth: Int get() = parents.size + parents.count { it.second != null }

    fun leaveStation() {
        cancelRequest()
        val parent = parents.removeLastOrNull()
        if (parent == null && direct) return close()
        selection.value = parent?.first
        currentStation.value = parent?.second
    }

    fun fromLine(stop: BusStop) {
        val parent = selection.value ?: return
        parents.addLast(parent to currentStation.value)
        openStation(StationInfo(stop, listOf(parent.route)), lookup = true)
    }

    fun openStation(info: StationInfo, lookup: Boolean = false) {
        cancelRequest()
        val pending = SelectedStation(info)
        currentStation.value = pending
        selection.value = null
        job = viewModelScope.launch {
            if (local) {
                val result = try {
                    SelectedStation(StationInfo(info.stop, cache.routesAt(info.stop.key)), loading = false, cached = true)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    SelectedStation(info, loading = false, incomplete = true)
                }
                if (currentStation.value === pending) currentStation.value = result
                return@launch
            }
            val exact = if (!lookup) info else try {
                source.stations(City.ZHUHAI, info.stop.name, 1).stations
                    .singleOrNull { it.stop.key == info.stop.key }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val resolved = exact ?: info
            val cached = try {
                cache.saveStop(resolved.stop)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (currentStation.value === pending) {
                currentStation.value = SelectedStation(resolved, false, cached, exact == null)
            }
        }
    }
    private val selection = MutableStateFlow<SelectedLine?>(null)
    val detail = selection.asStateFlow()

    fun back() {
        if (direct && currentStation.value == null) return close()
        cancelRequest()
        selection.value = null
    }

    fun select(route: BusRoute) {
        val results = (mutable.value as? LineState.Query)?.result ?: return
        val candidates = currentStation.value?.info?.routes ?: (results as? LinePage)?.routes.orEmpty()
        val fromCache = local && currentStation.value?.refreshed != true
        val pending = SelectedLine(route, route.reverseIn(candidates), offline = fromCache)
        cancelRequest()
        selection.value = pending
        job = viewModelScope.launch {
            val response = try {
                val data = if (fromCache) {
                    LineGeometry(checkNotNull(cache.route(route.key)), emptyList())
                } else source.detail(route)
                if (fromCache) {
                    selection.value = pending.copy(route = data.detail.route, data = data, cached = true)
                    return@launch
                }
                val savedKey = try {
                    cache.saveRoute(data.detail)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                val stored = data.detail.route.copy(key = savedKey ?: route.key)
                pending.copy(
                    route = stored,
                    data = data.copy(detail = data.detail.copy(route = stored)),
                    cached = savedKey != null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val previous = try {
                    cache.route(route.key)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                pending.copy(
                    route = previous?.route ?: route,
                    data = previous?.let { LineGeometry(it, emptyList()) },
                    cached = previous != null,
                    offline = previous != null,
                    error = e as? LineFailure ?: LineFailure(LineIssue.SERVICE),
                )
            }
            if (selection.value === pending) selection.value = response
        }
    }
    private val mutable = MutableStateFlow<LineState>(LineState.Closed)
    val state = mutable.asStateFlow()
    private var job: Job? = null

    fun open(keyword: String, localOnly: Boolean = false) {
        if (keyword.isBlank()) return
        close()
        val query = if (mode == SearchMode.ROUTE) keyword.routeKeyword() else keyword.trim()
        load(query, 1, localOnly)
    }

    fun openSaved(key: TransitKey) {
        close()
        val pending = LineState.Query("", 1, local = true, savedKey = key)
        mutable.value = pending
        job = viewModelScope.launch {
            try {
                when (key) {
                    is RouteKey -> {
                        val route = checkNotNull(cache.route(key)).route
                        val routes = cache.searchRoutes(search.network, route.number ?: route.name)
                        mutable.value = pending.copy(result = LinePage(routes, false))
                        select(route)
                    }
                    is StopKey -> {
                        val stop = checkNotNull(cache.stop(key))
                        mutable.value = pending.copy(result = StationPage(emptyList(), false))
                        openStation(StationInfo(stop, emptyList()))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.value = pending.copy(cacheFailed = true)
            }
        }
    }

    fun close() {
        cancelRequest()
        parents.clear()
        currentStation.value = null
        selection.value = null
        mutable.value = LineState.Closed
    }

    fun viewResult(route: BusRoute) {
        record?.invoke(SearchMode.ROUTE, route.name)
        select(route)
    }

    fun viewResult(info: StationInfo) {
        record?.invoke(SearchMode.STOP, info.stop.name)
        openStation(info)
    }

    fun load(keyword: String, page: Int, localOnly: Boolean = false) {
        job?.cancel()
        val pending = LineState.Query(keyword, page, local = localOnly)
        mutable.value = pending
        job = viewModelScope.launch {
            val data = search.load(mode, keyword, page, localOnly)
            val response = pending.copy(
                result = data.result,
                failure = data.failure,
                local = data.local,
                cacheFailed = data.cacheFailed,
            )
            if (mutable.value === pending) {
                mutable.value = response
            }
        }
    }
}
