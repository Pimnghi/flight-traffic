package com.flight.traffic.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import com.flight.traffic.domain.repository.CityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

typealias SearchMode = com.flight.traffic.domain.model.SearchKind

data class HomeUiState(
    val city: String,
    val mode: SearchMode = SearchMode.ROUTE,
    val query: String = "",
) {
    val canSearch: Boolean get() = query.isNotBlank()
}

class HomeViewModel(
    cities: CityRepository,
    private val saved: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        HomeUiState(
            city = cities.defaultCity,
            mode = SearchMode.entries.find { it.name == saved.get<String>("mode") } ?: SearchMode.ROUTE,
            query = saved["query"] ?: "",
        ),
    )
    val uiState = mutableState.asStateFlow()

    fun selectMode(mode: SearchMode) {
        if (mutableState.value.mode == mode) return
        saved["mode"] = mode.name
        saved["query"] = ""
        mutableState.update { it.copy(mode = mode, query = "") }
    }

    fun editQuery(query: String) {
        saved["query"] = query
        mutableState.update { it.copy(query = query) }
    }
}
