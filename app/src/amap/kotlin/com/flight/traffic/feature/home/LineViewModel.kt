package com.flight.traffic.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.model.BusRoute
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.data.remote.amap.reverseIn
import com.flight.traffic.domain.repository.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface LineState {
    data object Closed : LineState
    data class Consent(val keyword: String) : LineState
    data class Query(
        val keyword: String,
        val page: Int,
        val result: TransitPage? = null,
        val failure: LineFailure? = null,
    ) : LineState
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
)

internal class LineViewModel(
    private val source: LineSearch,
    private val cache: TransitRepository,
    private val mode: SearchMode,
) : ViewModel() {
    private val currentStation = MutableStateFlow<SelectedStation?>(null)
    val station = currentStation.asStateFlow()
    private val parents = ArrayDeque<Pair<SelectedLine, SelectedStation?>>()

    fun leaveStation() {
        job?.cancel()
        val parent = parents.removeLastOrNull()
        selection.value = parent?.first
        currentStation.value = parent?.second
    }

    fun fromLine(stop: BusStop) {
        val parent = selection.value ?: return
        parents.addLast(parent to currentStation.value)
        openStation(StationInfo(stop, listOf(parent.route)), lookup = true)
    }

    fun openStation(info: StationInfo, lookup: Boolean = false) {
        job?.cancel()
        val pending = SelectedStation(info)
        currentStation.value = pending
        selection.value = null
        job = viewModelScope.launch {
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
        job?.cancel()
        selection.value = null
    }

    fun select(route: BusRoute) {
        val results = (mutable.value as? LineState.Query)?.result ?: return
        val candidates = currentStation.value?.info?.routes ?: (results as? LinePage)?.routes.orEmpty()
        val pending = SelectedLine(route, route.reverseIn(candidates))
        job?.cancel()
        selection.value = pending
        job = viewModelScope.launch {
            val response = try {
                val data = source.detail(route)
                val saved = try {
                    cache.saveRoute(data.detail)
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                pending.copy(data = data, cached = saved)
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

    fun open(keyword: String) {
        if (keyword.isNotBlank()) mutable.value = LineState.Consent(keyword.trim())
    }

    fun close() {
        job?.cancel()
        parents.clear()
        currentStation.value = null
        selection.value = null
        mutable.value = LineState.Closed
    }

    fun load(keyword: String, page: Int) {
        job?.cancel()
        val pending = LineState.Query(keyword, page)
        mutable.value = pending
        job = viewModelScope.launch {
            val response = try {
                val pageData = when (mode) {
                    SearchMode.ROUTE -> source.search(City.ZHUHAI, keyword, page)
                    SearchMode.STOP -> source.stations(City.ZHUHAI, keyword, page)
                }
                pending.copy(result = pageData)
            } catch (e: CancellationException) {
                throw e
            } catch (e: LineFailure) {
                pending.copy(failure = e)
            } catch (_: Exception) {
                pending.copy(failure = LineFailure(LineIssue.SERVICE))
            }
            if (mutable.value === pending) mutable.value = response
        }
    }
}
