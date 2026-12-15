package com.flight.traffic.domain.repository

import com.flight.traffic.domain.model.BusRoute
import com.flight.traffic.domain.model.City

fun interface LineSearch {
    suspend fun search(city: City, keyword: String, page: Int): LinePage
}

data class LinePage(val routes: List<BusRoute>, val hasNext: Boolean)

enum class LineIssue { AUTH, LIMIT, NETWORK, INVALID_DATA, SERVICE }

class LineFailure(val issue: LineIssue, val code: Int? = null) : Exception()
