package com.flight.traffic.feature.favorite

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.TransitRepository
import com.flight.traffic.domain.repository.TransitPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class FavoriteState(
    val plans: List<TransitPlan> = emptyList(),
    val routes: List<BusRoute> = emptyList(),
    val stops: List<BusStop> = emptyList(),
    val reverseKeys: Map<RouteKey, RouteKey> = emptyMap(),
    val busy: Boolean = false,
    val failed: Boolean = false,
) {
    operator fun contains(key: TransitKey): Boolean = when (key) {
        is RouteKey -> routes.any { it.key == key } || key in reverseKeys.values
        is StopKey -> stops.any { it.key == key }
    }
}

class FavoriteViewModel(
    private val repository: TransitRepository,
    private val network: Network,
) : ViewModel() {
    private val mutable = MutableStateFlow(FavoriteState())
    val state = mutable.asStateFlow()

    init {
        reload()
    }

    fun reload() = update {}

    fun setPlan(plan: TransitPlan, selected: Boolean) = update {
        repository.setPlanFavorite(network, plan, selected)
    }

    fun setFavorite(key: TransitKey, selected: Boolean, reverse: RouteKey? = null) = update {
        when (key) {
            is RouteKey -> repository.setFavorite(key, selected, reverse)
            is StopKey -> repository.setFavorite(key, selected)
        }
    }

    private fun update(write: suspend () -> Unit) {
        val previous = mutable.value
        if (previous.busy) return
        mutable.value = previous.copy(busy = true, failed = false)
        viewModelScope.launch {
            try {
                write()
                val saved = repository.favorites(network)
                mutable.value = FavoriteState(
                    routes = saved.routes, stops = saved.stops, reverseKeys = saved.reverseKeys,
                    plans = repository.favoritePlans(network),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.value = previous.copy(failed = true)
            }
        }
    }
}
