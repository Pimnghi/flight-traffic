package com.flight.traffic.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.data.repository.SearchResult
import com.flight.traffic.domain.model.HistoryEntry
import com.flight.traffic.domain.model.SearchKind
import com.flight.traffic.domain.model.TransitKey
import com.flight.traffic.domain.repository.TransitRepository
import com.flight.traffic.domain.repository.GeoPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal const val RECENT_COUNT = 5
private const val HISTORY_BATCH = 50

internal interface SearchActions {
    val stationAddress: (suspend (GeoPoint) -> String?)?
    @androidx.compose.runtime.Composable
    fun ResultsPage(kind: SearchKind, keyword: String, onBack: () -> Unit)
    @androidx.compose.runtime.Composable
    fun SavedPage(key: TransitKey, onBack: () -> Unit)
}

sealed interface Results {
    data object Idle : Results
    data object Loading : Results
    data object Failed : Results
    data class Ready(val items: List<SearchResult>) : Results
}

data class SearchState(
    val demo: Boolean,
    val results: Results = Results.Idle,
    val history: List<HistoryEntry> = emptyList(),
    val historyFailed: Boolean = false,
    val moreHistory: Boolean = false,
    val expandingHistory: Boolean = false,
)

class SearchViewModel(
    private val repository: TransitRepository,
    internal val catalog: SearchCatalog,
) : ViewModel() {
    private val city = catalog.network.city
    private val mutable = MutableStateFlow(SearchState(catalog.demo))
    val state = mutable.asStateFlow()
    private val mutex = Mutex()
    private var queryJob: Job? = null
    private var fullHistory = false
    private var historyLimit = RECENT_COUNT

    fun showFullHistory(show: Boolean) {
        if (fullHistory == show) return
        fullHistory = show
        historyLimit = if (show) HISTORY_BATCH else RECENT_COUNT
        if (show) refresh()
        else mutable.update {
            it.copy(history = it.history.take(RECENT_COUNT), moreHistory = false, expandingHistory = false)
        }
    }

    fun loadMoreHistory() {
        if (!fullHistory || !mutable.value.moreHistory || mutable.value.expandingHistory) return
        mutable.update { it.copy(expandingHistory = true) }
        historyLimit += HISTORY_BATCH
        refresh()
    }

    init {
        refresh()
    }

    fun reset() {
        queryJob?.cancel()
        mutable.update { it.copy(results = Results.Idle) }
    }

    fun submit(kind: SearchKind, input: String) {
        val keyword = input.trim()
        if (keyword.isBlank()) return
        queryJob?.cancel()
        mutable.update { it.copy(results = Results.Loading) }
        queryJob = viewModelScope.launch {
            val result = try {
                Results.Ready(catalog.search(kind, keyword))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Results.Failed
            }
            ensureActive()
            mutable.update { it.copy(results = result) }
        }
    }

    fun recordViewed(kind: SearchKind, name: String, target: TransitKey) = changeHistory {
        val label = when (kind) {
            SearchKind.ROUTE -> name.substringBefore('(').substringBefore('（').trim().ifEmpty { name }
            SearchKind.STOP -> name
        }
        repository.recordSearch(city, kind, label, target)
    }

    fun refresh() = changeHistory {}
    fun delete(id: Long) = changeHistory { repository.deleteHistory(city, id) }
    fun clear() = changeHistory { repository.clearHistory(city) }

    private fun changeHistory(action: suspend () -> Unit) {
        viewModelScope.launch { mutex.withLock { updateHistory(action) } }
    }

    private suspend fun updateHistory(action: suspend () -> Unit) {
        try {
            action()
            val limit = historyLimit
            val history = repository.history(city, if (fullHistory) limit + 1 else limit)
            if (limit < historyLimit) return
            val visible = historyLimit
            mutable.update {
                it.copy(
                    history = history.take(visible),
                    historyFailed = false,
                    moreHistory = fullHistory && history.size > visible,
                    expandingHistory = false,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mutable.update { it.copy(historyFailed = true, expandingHistory = false) }
        }
    }
}
