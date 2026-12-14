package com.flight.traffic.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.TransitRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface DetailState {
    data object Loading : DetailState
    data object Missing : DetailState
    data object Failed : DetailState
    data class Line(val detail: RouteDetail, val directions: List<BusRoute>) : DetailState
    data class Station(val stop: BusStop, val routes: List<BusRoute>) : DetailState
}

class DetailViewModel(
    private val repository: TransitRepository,
    private val key: TransitKey,
) : ViewModel() {
    private val mutable = MutableStateFlow<DetailState>(DetailState.Loading)
    val state = mutable.asStateFlow()
    private var request: Job? = null

    init {
        load()
    }

    fun load() {
        request?.cancel()
        mutable.value = DetailState.Loading
        request = viewModelScope.launch {
            mutable.value = try {
                when (key) {
                    is RouteKey -> repository.route(key)?.let {
                        DetailState.Line(it, repository.directions(key))
                    }
                    is StopKey -> repository.stop(key)?.let {
                        DetailState.Station(it, repository.routesAt(key))
                    }
                } ?: DetailState.Missing
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                DetailState.Failed
            }
        }
    }
}
