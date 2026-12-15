package com.flight.traffic.feature.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.domain.repository.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NearbyViewModel(
    private val catalog: SearchCatalog,
    private val repository: TransitRepository,
    private val source: NearbySource? = null,
) : ViewModel() {
    private val mutable = MutableStateFlow<NearbyStatus>(if (source == null) NearbyStatus.Unavailable else NearbyStatus.Idle)
    private var request: Job? = null
    val state = mutable.asStateFlow()

    init {
        if (source == null) refresh()
    }

    fun stop() {
        request?.cancel()
        if (mutable.value == NearbyStatus.Loading) mutable.value = NearbyStatus.Idle
    }

    fun denied() {
        stop()
        mutable.value = NearbyStatus.PermissionRequired
    }

    fun refresh() {
        if (mutable.value == NearbyStatus.Loading) return
        mutable.value = NearbyStatus.Loading
        request = viewModelScope.launch {
            val result = try {
                if (source != null) {
                    source.nearby(catalog.network.copy(source = "amap"))
                } else if (catalog.demo) {
                    // Fixed layout examples measured from the first demo stop, never the device.
                    val rows = catalog.stops("").drop(1).zip(listOf(320, 760)) { stop, meters ->
                        val lines = repository.routesAt(stop.key).map { it.name }.distinct()
                        NearbyStop(stop, meters, lines)
                    }
                    NearbyStatus.Ready(rows)
                } else {
                    NearbyStatus.Unavailable
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                NearbyStatus.PermissionRequired
            } catch (e: LineFailure) {
                NearbyStatus.SearchError(e)
            } catch (_: Exception) {
                NearbyStatus.Failed
            }
            ensureActive()
            mutable.value = result
        }
    }
}
