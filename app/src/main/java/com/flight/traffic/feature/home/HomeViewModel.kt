package com.flight.traffic.feature.home

import androidx.lifecycle.ViewModel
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

class HomeViewModel(cities: CityRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(HomeUiState(cities.defaultCity))
    val uiState = mutableState.asStateFlow()

    fun selectMode(mode: SearchMode) {
        mutableState.update { if (it.mode == mode) it else it.copy(mode = mode, query = "") }
    }

    fun editQuery(query: String) {
        mutableState.update { it.copy(query = query) }
    }
}
