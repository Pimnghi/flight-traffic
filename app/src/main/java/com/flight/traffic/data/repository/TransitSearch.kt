package com.flight.traffic.data.repository

import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.model.Network
import com.flight.traffic.domain.model.SearchKind
import com.flight.traffic.domain.repository.*
import kotlinx.coroutines.CancellationException

internal data class SearchPage(
    val result: TransitPage? = null,
    val failure: LineFailure? = null,
    val local: Boolean = false,
    val cacheFailed: Boolean = false,
)

internal class TransitSearch(
    private val source: LineSearch,
    private val cache: TransitRepository,
    private val city: City,
) {
    val network = Network(city.code, "amap")

    suspend fun load(kind: SearchKind, keyword: String, page: Int, localOnly: Boolean): SearchPage {
        val failure = if (localOnly) null else try {
            val result = when (kind) {
                SearchKind.ROUTE -> source.search(city, keyword, page)
                SearchKind.STOP -> source.stations(city, keyword, page)
            }
            return SearchPage(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e as? LineFailure ?: LineFailure(LineIssue.SERVICE)
        }
        // The local database has no equivalent of a provider's second or later page.
        if (page != 1) return SearchPage(failure = failure)
        return try {
            val result = when (kind) {
                SearchKind.ROUTE -> LinePage(cache.searchRoutes(network, keyword), false)
                SearchKind.STOP -> StationPage(cache.searchStops(network, keyword).map {
                    StationInfo(it, cache.routesAt(it.key))
                }, false)
            }
            SearchPage(result, failure, local = true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SearchPage(failure = failure, local = true, cacheFailed = true)
        }
    }
}
