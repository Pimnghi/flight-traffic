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
                FLightTrafficTheme { TrafficNavHost(search, repo, Network("test", "demo")) }
            }
        }
        compose.waitForIdle()
    }

    @After
    fun closeDatabase() {
        helper?.close()
    }

    @Test
    fun settingsOpensPrivacyAndInstalledVersion() {
        compose.onNodeWithText("设置").performClick()
        compose.onNodeWithText("隐私政策").performScrollTo().performClick()
        compose.onNodeWithText("本地存储").assertIsDisplayed()
        compose.onNodeWithText("返回").performClick()
        compose.onNodeWithText("关于应用").performScrollTo().performClick()
        val context = compose.activity
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        awaitText(context.getString(R.string.version_label, info.versionName,
            androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)))
        compose.onNodeWithText("返回").performClick()
        compose.onNode(hasText("设置") and hasClickAction()).assertIsSelected()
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
        compose.onNodeWithText("我的收藏").assertIsDisplayed()
        compose.onNodeWithText("设置").performClick()
        compose.onNodeWithText("主题模式").assertIsDisplayed()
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
        compose.onNodeWithText("示例 1 路").assertIsDisplayed().performClick()
        awaitText("途经线路（2 个方向）")
        compose.onNodeWithText("暂无站点坐标").assertIsDisplayed()
        compose.onNodeWithText("返回").performClick()
        awaitText("查询结果（1）")
        compose.onNodeWithText("返回首页").performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("测试站")
    }

    private fun awaitText(text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun nearbyUsesDemoReferenceAndOpensStation() {
        useTestDatabase()
        awaitText("测试站 · 320 米")
        compose.onNodeWithText("查看附近").performClick()
        awaitText("演示距离以示例广场为起点，与您的位置无关")
        compose.onNodeWithText("重新加载").performClick()
        awaitText("760 米")
        compose.onNodeWithText("测试站").performClick()
        awaitText("途经线路（2 个方向）")
        compose.onNodeWithText("返回").performClick()
        awaitText("320 米")
        compose.onNodeWithText("返回").performClick()
        compose.onNodeWithText("首页").assertIsSelected()
    }

    @Test
    fun transferFiltersValidatesSwapsAndRestoresEndpoints() {
        useTestDatabase()
        compose.onNodeWithText("换乘").performClick()
        compose.onNodeWithText("选择起点站").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("公园")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("示例公园").fetchSemanticsNodes().size == 1 &&
                compose.onAllNodesWithText("示例广场").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("示例公园").performClick()
        compose.onNodeWithText("选择终点站").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("示例公园").fetchSemanticsNodes().size == 2
        }
        compose.onAllNodesWithText("示例公园")[1].performClick()
        awaitText("起点和终点不能是同一站")
        compose.onNode(hasText("终点") and hasText("示例公园")).performClick()
        awaitText("测试站")
        compose.onNodeWithText("测试站").performClick()
        compose.onNodeWithText("互换起终点").performClick()
        compose.onNode(hasText("起点") and hasText("测试站")).assertIsDisplayed()
        compose.onNodeWithText("查询换乘方案").assertIsNotEnabled()
        compose.onNodeWithText("首页").performClick()
        compose.onNodeWithText("换乘").performClick()
        compose.onNode(hasText("终点") and hasText("示例公园")).assertIsDisplayed()
    }

    @Test
    fun favoritesFollowDirectionAndStayInSyncAcrossScreens() {
        useTestDatabase()
        compose.onNode(hasSetTextAction()).performTextInput("1")
        compose.onNodeWithText("查询").performClick()
        val outbound = "示例广场 → 示例公园"
        awaitText(outbound)
        compose.onNodeWithText(outbound).performClick()
        awaitText("06:00")
        compose.onNodeWithText("收藏").performClick()
        awaitText("取消收藏")
        compose.onNodeWithText("切换方向").performClick()
        awaitText("06:30")
        compose.onNodeWithText("收藏").performClick()
        awaitText("取消收藏")
        compose.onNodeWithText("取消收藏").performClick()
        awaitText("收藏")
        compose.onNodeWithText("测试站").performScrollTo().performClick()
        awaitText("站点详情")
        awaitText("途经线路（2 个方向）")
        compose.onNodeWithText("收藏").performClick()
        awaitText("取消收藏")
        compose.onNodeWithText("返回").performClick()
        awaitText("06:30")
        compose.onNodeWithText("返回").performClick()
        compose.onNodeWithText("返回首页").performClick()
        compose.onNodeWithText(outbound).performScrollTo().performClick()
        awaitText("06:00")
        compose.onNodeWithText("取消收藏").assertIsDisplayed()
        compose.onNodeWithText("返回").performClick()
        compose.onNodeWithText("全部收藏").performScrollTo().performClick()
        compose.onNodeWithText("线路（1）").assertIsSelected()
        compose.onNodeWithText(outbound).performClick()
        awaitText("06:00")
        compose.onNodeWithText("取消收藏").performClick()
        awaitText("收藏")
        compose.onNodeWithText("返回").performClick()
        awaitText("暂无收藏线路")
        compose.onNodeWithText("站点（1）").performClick()
        compose.onNodeWithText("测试站").performClick()
        awaitText("站点详情")
        compose.onNodeWithText("取消收藏").assertIsDisplayed()
        compose.onNodeWithText("返回").performClick()
        compose.onNodeWithText("站点（1）").assertIsSelected()
        compose.onNodeWithText("取消收藏").performClick()
        awaitText("暂无收藏站点")
        compose.onNodeWithText("首页").performClick()
        compose.onNodeWithText("暂无收藏线路").assertIsDisplayed()
    }

    @Test
    fun switchDirectionOpenStopAndReturnToSearch() {
        useTestDatabase()
        compose.onNode(hasSetTextAction()).performTextInput("1")
        compose.onNodeWithText("查询").performClick()
        awaitText("示例广场 → 示例公园")
        compose.onNodeWithText("示例广场 → 示例公园").performClick()
        awaitText("06:00")
        compose.onNodeWithText("切换方向").performClick()
        awaitText("06:30")
        compose.onNodeWithText("22:30").assertIsDisplayed()
        compose.onNodeWithText("2 元").assertIsDisplayed()
        compose.onNode(hasText("示例公园") and hasText("起点")).assertIsDisplayed()
        compose.onNodeWithText("测试站").performScrollTo().performClick()
        awaitText("途经线路（2 个方向）")
        compose.onNodeWithText("示例广场 → 示例公园").performClick()
        awaitText("06:00")
        compose.onNodeWithText("返回").performClick()
        awaitText("途经线路（2 个方向）")
        compose.onNodeWithText("返回").performClick()
        awaitText("06:30")
        compose.onNodeWithText("返回").performClick()
        awaitText("查询结果（2）")
        compose.onNode(hasSetTextAction()).assertTextContains("1")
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
        compose.onNodeWithText("全部记录").performScrollTo().performClick()
        awaitText("删除")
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
