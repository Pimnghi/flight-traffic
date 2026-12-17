package com.flight.traffic

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.flight.traffic.domain.model.HistoryEntry
import com.flight.traffic.domain.model.SearchKind
import com.flight.traffic.feature.home.HomeUiState
import com.flight.traffic.feature.search.SearchScreen
import com.flight.traffic.feature.search.SearchState
import org.junit.Rule
import org.junit.Test

class SearchHistoryTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun hidingHistoryRemovesSectionAndEntry() {
        var opened = false
        val visible = mutableStateOf(true)
        val history = listOf(
            HistoryEntry(1, SearchKind.STOP, "香洲", 1),
            HistoryEntry(2, SearchKind.ROUTE, "1路", 2),
        )
        compose.setContent {
            SearchScreen(
                input = HomeUiState("珠海市"), showRecent = visible.value,
                state = SearchState(demo = false, history = history),
                onBack = {}, onMode = {}, onEdit = {}, onSubmit = {}, onDetail = {},
                onRepeat = {}, onAllHistory = { opened = true }, onClear = {}, onReload = {},
            )
        }
        compose.onNode(hasText("香洲") and hasText("站点")).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("1路") and hasText("线路")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("全部记录").performScrollTo().performClick()
        compose.runOnIdle { check(opened) }
        compose.runOnIdle { visible.value = false }
        for (text in listOf("最近搜索", "搜索历史", "全部记录", "清空", "香洲", "1路", "已隐藏最近搜索")) {
            compose.onNodeWithText(text).assertDoesNotExist()
        }
        compose.onNodeWithText("公交查询").assertIsDisplayed()
    }
}
