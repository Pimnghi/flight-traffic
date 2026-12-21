package com.flight.traffic.feature.home

import com.flight.traffic.BuildConfig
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
import com.flight.traffic.domain.model.reverseIn
import com.flight.traffic.domain.model.routeDisplayName
import com.flight.traffic.domain.model.sameTerminus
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
        val appendFailure: LineFailure? = null,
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

internal class LineViewModel(
    private val source: LineSearch,
    private val cache: TransitRepository,
    private val mode: SearchMode,
    private val record: ((SearchMode, String, TransitKey) -> Unit)? = null,
    private val onlineAvailable: Boolean = BuildConfig.HAS_MAP_KEY,
) : ViewModel() {
    private val search = TransitSearch(source, cache, City.ZHUHAI)
    private val query get() = mutable.value as? LineState.Query
    val local get() = query?.local == true
    val direct get() = query?.direct == true
    private val currentStation = MutableStateFlow<SelectedStation?>(null)
    val station = currentStation.asStateFlow()
    private val parents = ArrayDeque<Pair<SelectedLine, SelectedStation?>>()
    private fun cancelRequest() {
        job?.cancel()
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
        openStation(StationInfo(stop, listOf(parent.route)))
    }

    private suspend fun latestStation(stop: BusStop): StationInfo? {
        if (!onlineAvailable) return null
        val keyword = stop.name.removeSuffix("(公交站)").removeSuffix("（公交站）").trim()
        if (keyword.isEmpty()) return null
        // Bound the lookup for common names and never substitute a different platform.
        for (page in 1..3) {
            val result = source.stations(City.ZHUHAI, keyword, page)
            result.stations.singleOrNull { it.stop.key == stop.key }?.let { return it }
            if (!result.hasNext) break
        }
        return null
    }

    private fun openStation(info: StationInfo) {
        cancelRequest()
        val pending = SelectedStation(info)
        val fromCache = local
        currentStation.value = pending
        selection.value = null
        job = viewModelScope.launch {
            val fresh = try {
                latestStation(info.stop)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (currentStation.value !== pending) return@launch
            val result = if (fresh == null && fromCache) {
                try {
                    val routes = cache.routesAt(info.stop.key).ifEmpty { info.routes }
                    SelectedStation(info.copy(routes = routes), loading = false, cached = true, incomplete = true)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    SelectedStation(info, loading = false, incomplete = true)
                }
            } else {
                val resolved = fresh ?: info
                val cached = try {
                    cache.saveStop(resolved.stop)
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                SelectedStation(
                    resolved, loading = false, cached = cached,
                    incomplete = fresh == null, refreshed = fresh != null,
                )
            }
            if (currentStation.value === pending) currentStation.value = result
        }
    }

    private val selection = MutableStateFlow<SelectedLine?>(null)
    val detail = selection.asStateFlow()

    fun back() {
        if (direct && currentStation.value == null) return close()
        cancelRequest()
        selection.value = null
    }

    private suspend fun findSavedReverse(route: BusRoute) {
        if (!onlineAvailable || route.origin.isNullOrBlank() || route.destination.isNullOrBlank() ||
            route.sameTerminus || route.key.network != search.network
        ) return
        val current = query ?: return
        val visible = selection.value ?: return
        val reverse = try {
            source.search(City.ZHUHAI, route.name.routeDisplayName(), 1).routes.let { route.reverseIn(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return
        if (query !== current || selection.value !== visible) return
        mutable.value = current.copy(result = LinePage(listOf(route, reverse), false))
        selection.value = visible.copy(reverse = reverse)
    }

    fun select(route: BusRoute) {
        val results = (mutable.value as? LineState.Query)?.result ?: return
        val candidates = currentStation.value?.info?.routes ?: (results as? LinePage)?.routes.orEmpty()
        val savedRoute = query?.savedKey is RouteKey && currentStation.value == null
        val fromCache = local && currentStation.value?.refreshed != true
        val pending = SelectedLine(route, route.reverseIn(candidates), offline = fromCache)
        cancelRequest()
        selection.value = pending
        job = viewModelScope.launch {
            val response = try {
                val cached = if (fromCache) cache.route(route.key) else null
                if (cached != null) {
                    if (selection.value !== pending) return@launch
                    val data = LineGeometry(cached, emptyList())
                    selection.value = pending.copy(route = cached.route, data = data, cached = true)
                    if (savedRoute && pending.reverse == null) findSavedReverse(cached.route)
                    return@launch
                }
                // Only a verified reverse direction may be absent from a saved route's cache.
                if (fromCache && !(savedRoute && onlineAvailable && pending.reverse != null)) {
                    throw LineFailure(LineIssue.INVALID_DATA)
                }
                val data = source.detail(route)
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
                    offline = false,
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
    // Opening a detail cancels its own request, but must not interrupt pagination.
    private var appendJob: Job? = null

    fun open(keyword: String, localOnly: Boolean = false) {
        if (keyword.isBlank()) return
        close()
        val query = if (mode == SearchMode.ROUTE) keyword.routeKeyword() else keyword.trim()
        load(query, 1, localOnly)
    }

    private suspend fun recentName(key: TransitKey): String {
        check(onlineAvailable && key.network == search.network)
        return cache.history(key.network.city, 5).first { it.target == key }.keyword
    }

    fun openSaved(key: TransitKey) {
        close()
        val pending = LineState.Query("", 1, local = true, savedKey = key)
        mutable.value = pending
        job = viewModelScope.launch {
            try {
                when (key) {
                    is RouteKey -> {
                        val route = cache.route(key)?.route ?: run {
                            val data = source.detail(BusRoute(key, recentName(key), 0))
                            val stored = cache.saveRoute(data.detail)
                            data.detail.route.copy(key = stored)
                        }
                        val routes = cache.searchRoutes(key.network, route.name.routeDisplayName())
                        mutable.value = pending.copy(result = LinePage(routes, false))
                        select(route)
                    }
                    is StopKey -> {
                        val stop = cache.stop(key) ?: BusStop(key, recentName(key), 0)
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
        appendJob?.cancel()
        cancelRequest()
        parents.clear()
        currentStation.value = null
        selection.value = null
        mutable.value = LineState.Closed
    }

    fun viewResult(route: BusRoute) {
        record?.invoke(SearchMode.ROUTE, route.name, route.key)
        select(route)
    }

    fun viewResult(info: StationInfo) {
        record?.invoke(SearchMode.STOP, info.stop.name, info.stop.key)
        openStation(info)
    }

    fun loadMore() {
        val current = mutable.value as? LineState.Query ?: return
        val first = current.result ?: return
        if (!first.hasNext || appendJob?.isActive == true) return
        val pending = if (current.appendFailure == null) current else current.copy(appendFailure = null)
        mutable.value = pending
        appendJob = viewModelScope.launch {
            val page = pending.page + 1
            val data = search.load(mode, pending.keyword, page, localOnly = false)
            if (mutable.value !== pending) return@launch
            val next = data.result
            val combined = when {
                first is LinePage && next is LinePage ->
                    LinePage((first.routes + next.routes).distinctBy { it.key }, next.hasNext)
                first is StationPage && next is StationPage ->
                    StationPage((first.stations + next.stations).distinctBy { it.stop.key }, next.hasNext)
                else -> null
            }
            mutable.value = if (combined == null) {
                pending.copy(appendFailure = data.failure ?: LineFailure(LineIssue.INVALID_DATA))
            } else {
                pending.copy(page = page, result = combined)
            }
        }
    }

    fun load(keyword: String, page: Int, localOnly: Boolean = false) {
        appendJob?.cancel()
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
