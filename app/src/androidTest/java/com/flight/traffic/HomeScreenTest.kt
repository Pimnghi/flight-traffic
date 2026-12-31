package com.flight.traffic

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import com.flight.traffic.feature.settings.InfoScreen
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import com.flight.traffic.feature.transfer.TransferViewModel
import com.flight.traffic.feature.transfer.TransferScreen
import androidx.lifecycle.SavedStateHandle
import com.flight.traffic.feature.home.HomeUiState
import com.flight.traffic.feature.home.QueryField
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

    @Test
    fun homeCityButtonsOpenCityPickerAndMap() {
        awaitText("附近站点")
        compose.onNodeWithText("浮光出行").assertDoesNotExist()
        compose.onNode(hasText("首页") and !hasClickAction()).assertIsDisplayed()
        compose.onNodeWithText("出行").assertDoesNotExist()
        compose.onNodeWithText("搜索").assertExists()
        compose.onNodeWithText("附近站点").assertExists()
        compose.onNodeWithText("出行规划").assertExists()
        compose.onNodeWithText("珠海市").assertIsDisplayed()
        val page = compose.onNode(hasScrollAction() and hasAnyDescendant(hasText("附近站点")))
            .fetchSemanticsNode().boundsInRoot
        val art = compose.onNode(
            hasContentDescription("珠海大剧院的低饱和度极简矢量插画") and !hasClickAction()
        ).fetchSemanticsNode().boundsInRoot
        check(art.left == page.left && art.right == page.right && art.top == page.top)
        check(art.top == 0f)
        val title = compose.onNode(hasText("首页") and !hasClickAction()).fetchSemanticsNode().boundsInRoot
        compose.runOnIdle {
            val window = compose.activity.window
            val insets = checkNotNull(androidx.core.view.ViewCompat.getRootWindowInsets(window.decorView))
            check(title.top >= insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top)
            check(!androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars)
        }
        check(kotlin.math.abs(art.height - page.height * 2 / 3) <= 1f)
        val city = compose.onNodeWithText("珠海市").fetchSemanticsNode().boundsInRoot
        val map = compose.onNodeWithText("查看地图").assertHeightIsEqualTo(44.dp).fetchSemanticsNode().boundsInRoot
        val switch = compose.onNodeWithContentDescription("切换城市")
            .assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp).fetchSemanticsNode().boundsInRoot
        check(kotlin.math.abs(map.width - page.width / 3f) <= 1f)
        compose.runOnIdle {
            val screen = compose.activity.window.decorView
            check(kotlin.math.abs(city.top + map.bottom - screen.height) <= 2f)
            check(kotlin.math.abs(map.left + switch.right - screen.width) <= 2f)
        }
        compose.onNodeWithContentDescription("切换城市").performScrollTo().performClick()
        awaitText("默认城市")
        compose.onNodeWithContentDescription("返回").performClick()
        repeat(2) {
            compose.onNodeWithText("查看地图").performScrollTo().performClick()
            awaitText("地图")
            compose.onNodeWithText("同意并打开").assertDoesNotExist()
            compose.onNodeWithContentDescription("返回").performClick()
        }
    }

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
    fun landscapeRestoresStopsAndCanReopenPicker() {
        val db = DatabaseHelper(compose.activity, null)
        helper = db
        val catalog = SearchCatalog(SQLiteTransitRepository(db), Network("test", "demo"), true)
        val saved = SavedStateHandle(mapOf("start" to "stop-0", "end" to "stop-2"))
        compose.runOnUiThread {
            compose.activity.setContent {
                val model = viewModel(key = "restored-transfer") { TransferViewModel(catalog, saved = saved) }
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(640.dp, 320.dp))) {
                    FLightTrafficTheme {
                        TransferScreen(model, demo = true, onBack = {})
                    }
                }
            }
        }
        awaitText("示例广场")
        compose.onNodeWithText("示例公园").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("互换起终点").performClick()
        compose.onNodeWithText("示例公园").performScrollTo().performClick()
        awaitText("测试站")
        compose.onNodeWithText("测试站").performScrollTo().performClick()
        compose.runOnIdle {
            org.junit.Assert.assertEquals("stop-1", saved.get<String>("start"))
            org.junit.Assert.assertEquals("stop-0", saved.get<String>("end"))
        }
    }

    @Test
    fun narrowLargeTextShowsKeyboardOnlySearch() {
        compose.runOnUiThread {
            compose.activity.setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 1.6f)) {
                    FLightTrafficTheme {
                        Box(Modifier.width(300.dp)) {
                            QueryField(HomeUiState("珠海市"), true, {}, {})
                        }
                    }
                }
            }
        }
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        compose.onNodeWithText("查询").assertDoesNotExist()
    }

    @Test
    fun keyboardSearchClearAndHistoryAccessibility() {
        useTestDatabase()
        compose.onNodeWithText("搜索").performClick()
        val input = compose.onNode(hasSetTextAction()).assertHeightIsEqualTo(44.dp)
        compose.onNodeWithTag("searchTabs").assertWidthIsEqualTo(141.dp).assertHeightIsEqualTo(44.dp)
        input.performTextInput("123")
        compose.onNodeWithContentDescription("清除输入").performClick()
        input.assertIsFocused()
        compose.onNodeWithText("查询").assertDoesNotExist()
        input.performTextInput("1")
        compose.onNode(hasSetTextAction()).assertIsFocused()
        awaitSearchResult()
        openFirstRouteAndReturn()
        compose.onNodeWithText("全部记录").performScrollTo().performClick()
        val record = compose.onNode(hasText("示例 1 路") and hasText("线路"))
        compose.onNodeWithText("删除").assertDoesNotExist()
        record.performScrollTo().performTouchInput { longClick() }
        compose.onNodeWithText("删除这条搜索记录？").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        record.assertIsDisplayed().performTouchInput { longClick() }
        compose.onNodeWithText("删除").performClick()
        awaitText("暂无搜索记录")
    }

    @Test
    fun aboutLinksOpenDeveloperAndRepository() {
        val opened = mutableListOf<String>()
        val handler = object : UriHandler {
            override fun openUri(uri: String) { opened.add(uri) }
        }
        compose.runOnUiThread {
            compose.activity.setContent {
                FLightTrafficTheme {
                    CompositionLocalProvider(LocalUriHandler provides handler) {
                        InfoScreen(privacy = false, demo = false, back = {})
                    }
                }
            }
        }
        compose.onNodeWithText("Pimnghi").performScrollTo().performClick()
        compose.onNodeWithText("flight-traffic").performScrollTo().performClick()
        compose.runOnIdle {
            org.junit.Assert.assertEquals(
                listOf("https://github.com/Pimnghi", "https://github.com/Pimnghi/flight-traffic"),
                opened,
            )
        }
    }

    @Test
    fun settingsOpensPrivacyAndInstalledVersion() {
        compose.onNodeWithText("设置").performClick()
        compose.onNodeWithText("隐私政策").performScrollTo().performClick()
        compose.onNodeWithText("本地存储").assertIsDisplayed()
        compose.onNodeWithText("出行规划与高德服务").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("高德地图开放平台隐私权政策").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("关于").performScrollTo().performClick()
        val context = compose.activity
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        awaitText("版本")
        compose.onNodeWithText("关于").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.app_name)).assertIsDisplayed()
        awaitText(context.getString(R.string.version_label, info.versionName,
            androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)))
        compose.onNodeWithContentDescription("返回").performClick()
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
        compose.onNode(hasText("首页") and hasClickAction()).assertIsSelected()
        compose.onNodeWithText("查看地图").assertIsDisplayed()
        compose.onNode(hasText("首页") and !hasClickAction()).assertIsDisplayed()
        compose.onNodeWithText("搜索").performClick()
        compose.onNodeWithContentDescription("查线路").assertIsSelected()
    }

    @Test
    fun navigationPreservesSearchInputAndBackReturnsHome() {
        compose.onNodeWithText("搜索").performClick()
        compose.onNodeWithContentDescription("查站点").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("测试站")
        compose.onNodeWithContentDescription("返回首页").performClick()
        compose.onNodeWithText("出行规划").assertIsDisplayed()
        compose.onNodeWithText("同意并选择站点").assertDoesNotExist()
        compose.onNodeWithText("珠海市 · 高德公交规划").assertDoesNotExist()
        compose.onNodeWithText("收藏").performClick()
        compose.onNode(hasText("收藏") and !hasClickAction()).assertIsDisplayed()
        compose.onNodeWithText("设置").performClick()
        compose.onNodeWithText("外观").assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNode(hasText("首页") and hasClickAction()).assertIsSelected()
        compose.onNodeWithText("公交查询").assertDoesNotExist()
        compose.onNodeWithText("附近站点").assertExists()
        compose.onNodeWithText("常用线路").assertDoesNotExist()
        compose.onNodeWithText("最近搜索").assertDoesNotExist()
        compose.onNodeWithText("搜索").performClick()
        compose.onNodeWithText("暂无搜索记录").assertDoesNotExist()
        compose.onNodeWithContentDescription("查站点").assertIsSelected()
        compose.onNodeWithText("测试站").assertIsDisplayed()
    }

    @Test
    fun switchToStopsAndReturnFromResults() {
        useTestDatabase()
        compose.onNodeWithText("搜索").performClick()
        compose.onNodeWithText("查询").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextInput("测试站")
        compose.onNodeWithContentDescription("查站点").performClick()
        compose.onNodeWithText("查询").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).assertIsFocused()
        awaitSearchResult()
        compose.onNode(hasSetTextAction()).assertTextContains("测试站").assertIsDisplayed()
        compose.onNode(hasText("测试站") and !hasSetTextAction()).assertIsDisplayed().performClick()
        awaitText("途经 1 条线路")
        compose.onNodeWithText("暂无地址").assertIsDisplayed()
        compose.onNodeWithContentDescription("返回").performClick()
        awaitSearchResult()
        compose.onNodeWithContentDescription("返回搜索页").assertDoesNotExist()
        compose.onNodeWithContentDescription("返回首页").performClick()
        compose.onNodeWithText("搜索").performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("测试站")
    }

    private fun awaitAction(label: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitSearchResult() {
        compose.waitUntil(5_000) {
            compose.onAllNodes(
                androidx.compose.ui.test.hasTestTag("onlineRow") or androidx.compose.ui.test.hasTestTag("stationRow"),
            ).fetchSemanticsNodes().size == 1
        }
    }

    private fun awaitText(text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun nearbyUsesDemoReferenceAndOpensStation() {
        useTestDatabase()
        awaitText("演示：测试站")
        compose.onNodeWithText("查看附近").assertDoesNotExist()
        compose.onNodeWithText("320m", substring = true).assertDoesNotExist()
        compose.onNodeWithText("附近站点").performClick()
        awaitText("演示距离以示例广场为起点，与您的位置无关")
        compose.onNodeWithText("重新加载").performClick()
        awaitText("760m")
        compose.onNode(hasText("测试站") and !hasSetTextAction()).performClick()
        awaitText("途经 1 条线路")
        compose.onNodeWithContentDescription("返回").performClick()
        awaitText("320m")
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNode(hasText("首页") and hasClickAction()).assertIsSelected()
    }

    @Test
    fun transferFiltersValidatesSwapsAndRestoresEndpoints() {
        useTestDatabase()
        compose.onNodeWithText("出行规划").performClick()
        compose.onNodeWithText("选择起点站").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("公园")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("示例公园").fetchSemanticsNodes().size == 1 &&
                compose.onAllNodesWithText("示例广场").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("示例公园").performClick()
        compose.onNodeWithText("选择终点站").performClick()
        awaitText("示例公园")
        compose.onNodeWithText("示例公园").performClick()
        awaitText("起点和终点不能是同一站")
        compose.onAllNodesWithText("示例公园")[1].performClick()
        awaitText("测试站")
        compose.onNode(hasText("测试站") and !hasSetTextAction()).performClick()
        compose.onNodeWithContentDescription("互换起终点").performClick()
        org.junit.Assert.assertTrue(
            compose.onNodeWithText("测试站").fetchSemanticsNode().boundsInRoot.top <
                compose.onNodeWithText("示例公园").fetchSemanticsNode().boundsInRoot.top,
        )
        compose.onNodeWithText("查询出行方案").assertIsNotEnabled()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("出行规划").performClick()
        compose.onNodeWithText("示例公园").assertIsDisplayed()
    }

    @Test
    fun favoritesFollowDirectionAndStayInSyncAcrossScreens() {
        useTestDatabase()
        compose.onNodeWithText("搜索").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("1")
        compose.onNode(hasSetTextAction()).performImeAction()
        val outbound = "示例广场 -- 示例公园"
        awaitText("示例广场 -- 示例公园")
        compose.onNodeWithText("示例广场 -- 示例公园").performClick()
        awaitText("06:00")
        compose.onNodeWithContentDescription("收藏").performClick()
        awaitAction("取消收藏")
        compose.onNodeWithContentDescription("切换方向").performClick()
        awaitText("06:30")
        awaitAction("取消收藏")
        compose.onNodeWithText("测试站").performScrollTo().performClick()
        awaitText("站点详情")
        awaitText("途经 1 条线路")
        compose.onNodeWithContentDescription("收藏").performClick()
        awaitAction("取消收藏")
        compose.onNodeWithContentDescription("返回").performClick()
        awaitText("06:30")
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithContentDescription("返回搜索页").assertDoesNotExist()
        compose.onNodeWithContentDescription("返回首页").performClick()
        compose.onNodeWithText("收藏").performClick()
        compose.onNodeWithContentDescription("线路（1）").assertIsSelected()
        compose.onNodeWithText(outbound).performClick()
        awaitText("06:00")
        compose.onNodeWithContentDescription("切换方向").performClick()
        awaitText("06:30")
        compose.onNodeWithContentDescription("取消收藏").performClick()
        awaitAction("收藏")
        compose.onNodeWithContentDescription("返回").performClick()
        awaitText("暂无收藏线路")
        compose.onNodeWithContentDescription("站点（1）").performClick()
        compose.onNode(hasText("测试站") and !hasSetTextAction()).performClick()
        awaitText("站点详情")
        compose.onNodeWithContentDescription("取消收藏").assertIsDisplayed()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithContentDescription("站点（1）").assertIsSelected()
        compose.onNodeWithText("取消收藏").assertDoesNotExist()
        compose.onNode(hasText("测试站") and !hasSetTextAction()).performClick()
        awaitAction("取消收藏")
        compose.onNodeWithContentDescription("取消收藏").performClick()
        awaitAction("收藏")
        compose.onNodeWithContentDescription("返回").performClick()
        awaitText("暂无收藏站点")
        compose.onNode(hasText("首页") and hasClickAction()).performClick()
        compose.onNodeWithText("暂无收藏线路").assertDoesNotExist()
    }

    @Test
    fun switchDirectionOpenStopAndReturnToSearch() {
        useTestDatabase()
        compose.onNodeWithText("搜索").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("1")
        compose.onNode(hasSetTextAction()).performImeAction()
        awaitText("示例广场 -- 示例公园")
        compose.onNodeWithText("示例广场 -- 示例公园").performClick()
        awaitText("06:00")
        compose.onNodeWithContentDescription("切换方向").performClick()
        awaitText("06:30")
        compose.onNodeWithText("22:30").assertIsDisplayed()
        compose.onNodeWithText("2 元").assertIsDisplayed()
        compose.onNode(hasText("示例公园") and hasText("起点")).assertIsDisplayed()
        compose.onNodeWithText("测试站").performScrollTo().performClick()
        awaitText("途经 1 条线路")
        val outbound = "示例广场 -- 示例公园"
        val inbound = "示例公园 -- 示例广场"
        val line = compose.onNode(hasText(outbound) or hasText(inbound))
        line.performScrollTo()
        val isOutbound = compose.onAllNodesWithText(outbound).fetchSemanticsNodes().isNotEmpty()
        line.performClick()
        awaitText(if (isOutbound) "06:00" else "06:30")
        compose.onNodeWithContentDescription("返回").performClick()
        awaitText("途经 1 条线路")
        compose.onNodeWithContentDescription("返回").performClick()
        awaitText("06:30")
        compose.onNodeWithContentDescription("返回").performClick()
        awaitSearchResult()
        compose.onNodeWithContentDescription("返回搜索页").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).assertTextContains("1")
    }

    private fun openFirstRouteAndReturn() {
        compose.onNodeWithText("最近搜索").assertDoesNotExist()
        compose.onNodeWithText("示例广场 -- 示例公园").performClick()
        awaitText("06:00")
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithContentDescription("清除输入").performClick()
        awaitText("最近搜索")
    }

    @Test
    fun recentItemsOpenDetailsAndReturnDirectlyToSearch() {
        useTestDatabase()
        compose.onNodeWithText("搜索").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("1")
        compose.onNode(hasSetTextAction()).performImeAction()
        awaitSearchResult()
        openFirstRouteAndReturn()
        compose.onNode(hasText("示例 1 路") and hasText("线路")).performClick()
        awaitText("06:00")
        compose.onNodeWithContentDescription("返回").performClick()
        awaitText("最近搜索")
        compose.onNodeWithContentDescription("查站点").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("测试站")
        compose.onNode(hasSetTextAction()).performImeAction()
        awaitSearchResult()
        compose.onNode(hasText("测试站") and !hasSetTextAction()).performClick()
        awaitText("站点详情")
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithContentDescription("清除输入").performClick()
        compose.onNode(hasText("测试站") and hasText("站点")).performClick()
        awaitText("站点详情")
        compose.onNodeWithContentDescription("返回").performClick()
        awaitText("最近搜索")
        compose.onNodeWithText("搜索结果").assertDoesNotExist()
    }

    @Test
    fun routeDirectionsAndHistoryActions() {
        useTestDatabase()
        compose.onNodeWithText("搜索").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("1")
        compose.onNode(hasSetTextAction()).performImeAction()
        awaitSearchResult()
        compose.onNodeWithText("示例公园 - 示例广场").assertDoesNotExist()
        compose.onNodeWithText("示例广场 -- 示例公园").assertIsDisplayed()
        openFirstRouteAndReturn()
        compose.onNodeWithContentDescription("返回首页").performClick()
        compose.onNodeWithText("搜索").performClick()
        compose.onNodeWithContentDescription("查站点").performClick()
        compose.onNodeWithText("全部记录").performScrollTo().performClick()
        awaitText("示例 1 路")
        compose.onNodeWithText("公交查询").assertDoesNotExist()
        compose.onNodeWithText("全部记录").assertIsDisplayed()
        compose.onNode(hasText("示例 1 路") and hasClickAction()).performScrollTo().performClick()
        awaitSearchResult()
        compose.onNodeWithContentDescription("返回搜索页").assertDoesNotExist()
        compose.onNodeWithContentDescription("查线路").assertIsSelected()
        compose.onNodeWithContentDescription("返回首页").performClick()
        compose.onNodeWithText("搜索").performClick()
        compose.onNodeWithText("全部记录").performClick()
        compose.onNode(hasText("示例 1 路") and hasText("线路")).performScrollTo().performTouchInput { longClick() }
        compose.onNodeWithText("删除").performClick()
        awaitText("暂无搜索记录")
        compose.onNodeWithContentDescription("返回").performClick()
        assertHistoryHidden()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("示例 1 路") and !hasSetTextAction()).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithContentDescription("查站点").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("不存在的站")
        compose.onNode(hasSetTextAction()).performImeAction()
        awaitText("没有匹配的记录，请尝试其他关键词")
        compose.onNodeWithContentDescription("清除输入").performClick()
        assertHistoryHidden()
        compose.onNode(hasSetTextAction()).performTextReplacement("测试")
        compose.onNode(hasSetTextAction()).performImeAction()
        awaitSearchResult()
        compose.onNode(hasText("测试站") and !hasSetTextAction()).performClick()
        awaitText("途经 1 条线路")
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithContentDescription("清除输入").performClick()
        compose.onNode(hasText("测试站") and hasText("站点")).assertExists()
        compose.onNodeWithText("清空").assertDoesNotExist()
        compose.onNodeWithText("全部记录").performScrollTo().performClick()
        compose.onNodeWithContentDescription("清空").performClick()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithContentDescription("清空").performClick()
        compose.onNodeWithText("确认清空").performClick()
        awaitText("暂无搜索记录")
        compose.onNodeWithContentDescription("返回").performClick()
        assertHistoryHidden()
    }

    private fun assertHistoryHidden() {
        compose.onNode(hasSetTextAction()).assertExists()
        compose.onNodeWithText("最近搜索").assertDoesNotExist()
        compose.onNodeWithText("全部记录").assertDoesNotExist()
        compose.onNodeWithText("暂无搜索记录").assertDoesNotExist()
    }
}
