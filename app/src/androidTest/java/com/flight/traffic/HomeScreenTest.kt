package com.flight.traffic

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.flight.traffic.feature.navigation.TrafficNavHost
import com.flight.traffic.ui.theme.FLightTrafficTheme
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.domain.model.Network
import com.flight.traffic.feature.search.SearchViewModel
import org.junit.After
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private var helper: DatabaseHelper? = null

    private fun useTestDatabase() {
        val db = DatabaseHelper(compose.activity, null)
        helper = db
        val repo = SQLiteTransitRepository(db)
        compose.runOnUiThread {
            compose.activity.setContent {
                val search = viewModel(key = "test-search") {
                    SearchViewModel(repo, SearchCatalog(repo, Network("test", "demo"), true))
                }
                FLightTrafficTheme { TrafficNavHost(search) }
            }
        }
        compose.waitForIdle()
    }

    @After
    fun closeDatabase() {
        helper?.close()
    }

    @Test
    fun darkThemeShowsHomeAndNavigation() {
        compose.runOnUiThread {
            compose.activity.setContent {
                FLightTrafficTheme(darkTheme = true) { TrafficNavHost() }
            }
        }
        compose.onNodeWithText("珠海市").assertIsDisplayed()
        compose.onNodeWithText("首页").assertIsSelected()
        compose.onNodeWithText("查线路").assertIsSelected()
    }

    @Test
    fun navigationPreservesHomeInputAndBackReturnsHome() {
        compose.onNodeWithText("查站点").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("测试站")
        compose.onNodeWithText("换乘").performClick()
        compose.onNodeWithText("公交换乘规划暂未开放").assertIsDisplayed()
        compose.onNodeWithText("收藏").performClick()
        compose.onNodeWithText("线路与站点收藏页面暂未开放").assertIsDisplayed()
        compose.onNodeWithText("设置").performClick()
        compose.onNodeWithText("主题跟随系统，暂不支持手动切换").assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("首页").assertIsSelected()
        compose.onNodeWithText("查站点").assertIsSelected()
        compose.onNodeWithText("测试站").assertIsDisplayed()
    }

    @Test
    fun switchToStopsAndReturnFromResults() {
        useTestDatabase()
        compose.onNodeWithText("珠海市").assertIsDisplayed()
        compose.onNodeWithText("查询").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("123")
        compose.onNodeWithText("查站点").performClick()
        compose.onNodeWithText("查询").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("测试站")
        compose.onNodeWithText("查询").performClick()
        awaitText("查询结果（1）")
        compose.onNodeWithText("示例 1 路").assertIsDisplayed()
        compose.onNodeWithText("返回首页").performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("测试站")
    }

    private fun awaitText(text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun routeDirectionsAndHistoryActions() {
        useTestDatabase()
        compose.onNode(hasSetTextAction()).performTextInput("1")
        compose.onNodeWithText("查询").performClick()
        awaitText("查询结果（2）")
        compose.onNodeWithText("示例公园 → 示例广场").assertIsDisplayed()
        compose.onNodeWithText("示例广场 → 示例公园").assertIsDisplayed()
        compose.onNodeWithText("返回首页").performClick()
        compose.onNodeWithText("查站点").performClick()
        compose.onNode(hasText("1") and hasClickAction()).performScrollTo().performClick()
        awaitText("查询结果（2）")
        compose.onNodeWithText("查线路").assertIsSelected()
        compose.onNodeWithText("返回首页").performClick()
        compose.onNodeWithText("全部记录").performClick()
        awaitText("删除")
        compose.onAllNodesWithText("删除")[0].performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("1") and !hasSetTextAction()).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("查站点").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("不存在的站")
        compose.onNodeWithText("查询").performClick()
        awaitText("没有匹配的记录，请尝试其他关键词")
        awaitText("清空")
        compose.onNodeWithText("清空").performClick()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("清空").performClick()
        compose.onNodeWithText("确认清空").performClick()
        awaitText("暂无搜索记录")
    }
}
