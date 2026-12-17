package com.flight.traffic.feature.home

import androidx.compose.runtime.Composable

@Composable
internal fun onlineSearch(
    repository: com.flight.traffic.domain.repository.TransitRepository,
    history: com.flight.traffic.feature.search.SearchViewModel,
): com.flight.traffic.feature.search.SearchActions? = null

@Composable
internal fun CachedStationMap(
    stop: com.flight.traffic.domain.model.BusStop,
    visible: Boolean,
    request: Boolean,
    onDecision: (Boolean) -> Unit,
) = Unit
