package com.flight.traffic.feature.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.domain.model.BusStop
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
) {
    val sameStop get() = start != null && start.key == end?.key
    val valid get() = start != null && end != null && !sameStop
}

class TransferViewModel(
    private val catalog: SearchCatalog,
    private val planner: TransitPlanner? = null,
    private val saved: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    val available = planner != null && !catalog.demo
    private val mutable = MutableStateFlow(TransferState())
    val state = mutable.asStateFlow()
    private var job: Job? = null

    init {
        val start = saved.get<String>("start")
        val end = saved.get<String>("end")
        if (start != null || end != null) {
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
        saved["start"] = mutable.value.start?.key?.id
        saved["end"] = mutable.value.end?.key?.id
    }

    fun pick(endpoint: Endpoint) {
        mutable.update { it.copy(picking = endpoint) }
        filter("")
    }

    fun filter(query: String) {
        job?.cancel()
        mutable.update { it.copy(query = query, loading = true, failed = false, matches = emptyList()) }
        job = viewModelScope.launch {
            try {
                if (query.isNotBlank()) delay(180)
                val matches = catalog.stops(query)
                mutable.update { it.copy(matches = matches, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.update { it.copy(loading = false, failed = true) }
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

    fun plan() {
        val current = mutable.value
        if (!current.valid || !available || current.loading) return
        mutable.update { it.copy(loading = true, failed = false, plans = null) }
        job = viewModelScope.launch {
            try {
                val plans = checkNotNull(planner).plan(checkNotNull(current.start), checkNotNull(current.end))
                mutable.update { it.copy(plans = plans, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.update { it.copy(loading = false, failed = true) }
            }
        }
    }
}
