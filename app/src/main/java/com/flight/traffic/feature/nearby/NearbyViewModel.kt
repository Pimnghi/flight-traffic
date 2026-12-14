package com.flight.traffic.feature.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.domain.repository.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NearbyViewModel(
    private val catalog: SearchCatalog,
    private val repository: TransitRepository,
    private val source: NearbySource? = null,
) : ViewModel() {
    private val mutable = MutableStateFlow<NearbyStatus>(NearbyStatus.Unavailable)
    val state = mutable.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (mutable.value == NearbyStatus.Loading) return
        mutable.value = NearbyStatus.Loading
        viewModelScope.launch {
            mutable.value = try {
                if (catalog.demo) {
                    // Fixed layout examples measured from the first demo stop, never the device.
                    val rows = catalog.stops("").drop(1).zip(listOf(320, 760)) { stop, meters ->
                        val lines = repository.routesAt(stop.key).map { it.name }.distinct()
                        NearbyStop(stop, meters, lines)
                    }
                    NearbyStatus.Ready(rows)
                } else {
                    source?.nearby(catalog.network) ?: NearbyStatus.Unavailable
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                NearbyStatus.Failed
            }
        }
    }
}
