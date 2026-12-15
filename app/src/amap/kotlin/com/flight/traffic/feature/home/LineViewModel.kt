package com.flight.traffic.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.repository.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface LineState {
    data object Closed : LineState
    data class Consent(val keyword: String) : LineState
    data class Query(
        val keyword: String,
        val page: Int,
        val result: LinePage? = null,
        val failure: LineFailure? = null,
    ) : LineState
}

internal class LineViewModel(private val source: LineSearch) : ViewModel() {
    private val mutable = MutableStateFlow<LineState>(LineState.Closed)
    val state = mutable.asStateFlow()
    private var job: Job? = null

    fun open(keyword: String) {
        if (keyword.isNotBlank()) mutable.value = LineState.Consent(keyword.trim())
    }

    fun close() {
        job?.cancel()
        mutable.value = LineState.Closed
    }

    fun load(keyword: String, page: Int) {
        job?.cancel()
        val pending = LineState.Query(keyword, page)
        mutable.value = pending
        job = viewModelScope.launch {
            val response = try {
                pending.copy(result = source.search(City.ZHUHAI, keyword, page))
            } catch (e: CancellationException) {
                throw e
            } catch (e: LineFailure) {
                pending.copy(failure = e)
            } catch (_: Exception) {
                pending.copy(failure = LineFailure(LineIssue.SERVICE))
            }
            if (mutable.value === pending) mutable.value = response
        }
    }
}
