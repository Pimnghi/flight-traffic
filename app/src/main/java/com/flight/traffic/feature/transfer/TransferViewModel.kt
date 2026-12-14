package com.flight.traffic.feature.transfer

import androidx.lifecycle.ViewModel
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
) : ViewModel() {
    val available = planner != null && !catalog.demo
    private val mutable = MutableStateFlow(TransferState())
    val state = mutable.asStateFlow()
    private var job: Job? = null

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
    }

    fun swap() {
        job?.cancel()
        mutable.update { TransferState(start = it.end, end = it.start) }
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
