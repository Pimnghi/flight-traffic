package com.flight.traffic

import com.flight.traffic.data.repository.DefaultCityRepository
import com.flight.traffic.feature.home.HomeViewModel
import com.flight.traffic.feature.home.SearchMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.lifecycle.SavedStateHandle

class HomeViewModelTest {
    private val model = HomeViewModel(DefaultCityRepository())

    @Test
    fun restoresQueryAndClearsItOnModeChange() {
        val saved = SavedStateHandle()
        fun restored() = HomeViewModel(DefaultCityRepository(), saved)
        val first = restored()
        first.selectMode(SearchMode.STOP)
        first.editQuery("示例广场")
        assertEquals(first.uiState.value, restored().uiState.value)
        restored().selectMode(SearchMode.ROUTE)
        assertEquals("", restored().uiState.value.query)
    }

    @Test
    fun startsWithZhuhaiAndRouteSearch() {
        assertEquals("珠海市", model.uiState.value.city)
        assertEquals(SearchMode.ROUTE, model.uiState.value.mode)
        assertFalse(model.uiState.value.canSearch)
    }

    @Test
    fun ignoresWhitespaceForSubmission() {
        model.editQuery(" 　")
        assertFalse(model.uiState.value.canSearch)
        model.editQuery("测试")
        assertTrue(model.uiState.value.canSearch)
    }

    @Test
    fun onlyChangingModeClearsInput() {
        model.editQuery("123")
        model.selectMode(SearchMode.ROUTE)
        assertEquals("123", model.uiState.value.query)
        model.selectMode(SearchMode.STOP)
        assertEquals(SearchMode.STOP, model.uiState.value.mode)
        assertEquals("", model.uiState.value.query)
    }
}
