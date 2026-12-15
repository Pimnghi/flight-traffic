package com.flight.traffic.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.data.repository.SearchResult
import com.flight.traffic.domain.model.HistoryEntry
import com.flight.traffic.domain.model.SearchKind
import com.flight.traffic.domain.model.TransitKey
import com.flight.traffic.domain.repository.TransitRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal const val RECENT_COUNT = 3

internal interface SearchActions {
    fun submit(kind: SearchKind, keyword: String)
    fun openSaved(key: TransitKey)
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
)

class SearchViewModel(
    private val repository: TransitRepository,
    internal val catalog: SearchCatalog,
) : ViewModel() {
    private val city = catalog.network.city
    private val mutable = MutableStateFlow(SearchState(catalog.demo))
    val state = mutable.asStateFlow()
    private val mutex = Mutex()
    private var revision = 0
    private var fullHistory = false

    fun showFullHistory(show: Boolean) {
        if (fullHistory == show) return
        fullHistory = show
        if (show) refresh()
        else mutable.update { it.copy(history = it.history.take(RECENT_COUNT)) }
    }

    init {
        refresh()
    }

    fun reset() {
        revision++
        mutable.update { it.copy(results = Results.Idle) }
    }

    fun submit(kind: SearchKind, input: String, record: Boolean = true) {
        val keyword = input.trim()
        if (keyword.isBlank()) return
        val request = ++revision
        mutable.update { it.copy(results = Results.Loading) }
        viewModelScope.launch {
            mutex.withLock {
                if (request != revision) return@withLock
                val result = try {
                    Results.Ready(catalog.search(kind, keyword))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    Results.Failed
                }
                if (request == revision) mutable.update { it.copy(results = result) }
                if (record && result is Results.Ready) updateHistory { repository.recordSearch(city, kind, keyword) }
            }
        }
    }

    fun record(kind: SearchKind, keyword: String) = changeHistory {
        repository.recordSearch(city, kind, keyword)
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
            val history = repository.history(city, if (fullHistory) null else RECENT_COUNT)
            mutable.update {
                it.copy(history = if (fullHistory) history else history.take(RECENT_COUNT), historyFailed = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mutable.update { it.copy(historyFailed = true) }
        }
    }
}
