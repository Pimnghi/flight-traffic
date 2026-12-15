package com.flight.traffic.feature.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.repository.LineSearch
import com.flight.traffic.domain.repository.LineFailure
import com.flight.traffic.domain.repository.TransitPlan
import com.flight.traffic.domain.repository.TransitPlanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Endpoint { START, END }

data class TransferState(
    val start: BusStop? = null,
    val end: BusStop? = null,
    val picking: Endpoint? = null,
    val query: String = "",
    val matches: List<BusStop> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false,
    val plans: List<TransitPlan>? = null,
    val errorCode: Int? = null,
    val searched: Boolean = false,
) {
    val sameStop get() = start != null && end != null && (start.key == end.key ||
        (start.latitude != null && start.latitude == end.latitude && start.longitude == end.longitude))
    val valid get() = start != null && end != null && !sameStop
}

class TransferViewModel(
    private val catalog: SearchCatalog,
    private val planner: TransitPlanner? = null,
    private val saved: SavedStateHandle = SavedStateHandle(),
    private val online: LineSearch? = null,
) : ViewModel() {
    val available = planner != null && (online != null || !catalog.demo)
    private val mutable = MutableStateFlow(TransferState())
    val state = mutable.asStateFlow()
    private var job: Job? = null

    init {
        val start = saved.get<String>("start")
        val end = saved.get<String>("end")
        if (online == null && (start != null || end != null)) {
            mutable.value = TransferState(loading = true)
            job = viewModelScope.launch {
                try {
                    val from = start?.let { catalog.stopById(it) }
                    val to = end?.let { catalog.stopById(it) }
                    mutable.value = TransferState(from, to)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    mutable.value = TransferState(failed = true)
                }
            }
        }
    }

    private fun saveEndpoints() {
        if (online != null) return
        saved["start"] = mutable.value.start?.key?.id
        saved["end"] = mutable.value.end?.key?.id
    }

    fun pick(endpoint: Endpoint) {
        mutable.update { it.copy(picking = endpoint) }
        filter("")
    }

    fun filter(query: String) {
        job?.cancel()
        mutable.update { it.copy(query = query, loading = false, failed = false, matches = emptyList(), searched = false) }
        if (online == null) search()
    }

    fun search() {
        val query = mutable.value.query.trim()
        if (online != null && query.isBlank()) return
        job?.cancel()
        mutable.update { it.copy(loading = true, failed = false, errorCode = null, searched = true) }
        job = viewModelScope.launch {
            try {
                if (online == null && query.isNotBlank()) delay(180)
                val matches = online?.stations(City.ZHUHAI, query, 1)?.stations
                    ?.map { it.stop }?.filter { it.latitude != null } ?: catalog.stops(query)
                mutable.update { it.copy(matches = matches, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutable.update { it.copy(loading = false, failed = true, errorCode = (e as? LineFailure)?.code) }
            }
        }
    }

    fun choose(stop: BusStop?) {
        job?.cancel()
        mutable.update {
            TransferState(
                start = if (it.picking == Endpoint.START && stop != null) stop else it.start,
                end = if (it.picking == Endpoint.END && stop != null) stop else it.end,
                plans = if (stop == null) it.plans else null,
            )
        }
        saveEndpoints()
    }

    fun swap() {
        job?.cancel()
        mutable.update { TransferState(start = it.end, end = it.start) }
        saveEndpoints()
    }

    fun usePosition(stop: BusStop) {
        job?.cancel()
        mutable.update { TransferState(start = stop, end = it.end) }
    }

    fun plan() {
        val current = mutable.value
        if (!current.valid || !available || current.loading) return
        mutable.update { it.copy(loading = true, failed = false, plans = null, errorCode = null) }
        job = viewModelScope.launch {
            try {
                val plans = checkNotNull(planner).plan(checkNotNull(current.start), checkNotNull(current.end))
                mutable.update { it.copy(plans = plans, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutable.update { it.copy(loading = false, failed = true, errorCode = (e as? LineFailure)?.code) }
            }
        }
    }
}
