package com.flight.traffic

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.feature.search.SearchViewModel
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.*
import com.flight.traffic.feature.home.LineViewModel
import com.flight.traffic.feature.home.OnlineDialogs
import com.flight.traffic.ui.theme.FLightTrafficTheme
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class ResultPositionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun directSearchFallsBackToCacheAndRecordsOnlyOpenedResults() {
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int) = throw LineFailure(LineIssue.NETWORK)
            override suspend fun stations(city: City, keyword: String, page: Int) = throw LineFailure(LineIssue.NETWORK)
            override suspend fun detail(route: BusRoute) = throw AssertionError()
        }
        val network = Network(City.ZHUHAI.code, "amap")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        DatabaseHelper(context, null).use { db ->
            val repo = SQLiteTransitRepository(db)
            val route = BusRoute(RouteKey(network, "test5", "out"), "5路(甲站--乙站)", 1, number = "5")
            runBlocking {
                repo.saveRoute(RouteDetail(route, emptyList()))
                repo.saveStop(BusStop(StopKey(network, "stop"), "测试站", 1))
            }
            val history = SearchViewModel(repo, SearchCatalog(repo, network, false))
            val lines = LineViewModel(source, repo, SearchKind.ROUTE, history::recordViewed)
            val stops = LineViewModel(source, repo, SearchKind.STOP, history::recordViewed)
            compose.setContent {
                FLightTrafficTheme {
                    OnlineDialogs(lines, SearchKind.ROUTE, lines::close)
                    OnlineDialogs(stops, SearchKind.STOP, stops::close)
                }
            }
            compose.runOnIdle { stops.open("测试") }
            compose.waitUntil(5000) { compose.onAllNodesWithTag("stationRow").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("同意并查询").assertDoesNotExist()
            compose.onNodeWithContentDescription("返回搜索页").performClick()
            compose.runOnIdle { lines.open("5") }
            compose.waitUntil(5000) { compose.onAllNodesWithTag("onlineRow").fetchSemanticsNodes().isNotEmpty() }
            runBlocking { check(repo.history(network.city).isEmpty()) }
            compose.onNodeWithTag("onlineRow").performClick()
            compose.waitUntil(5000) { history.state.value.history.singleOrNull()?.keyword == "5路" }
            compose.waitUntil(5000) { compose.onAllNodesWithTag("detailName").fetchSemanticsNodes().isNotEmpty() }
        }
    }

    @Test
    fun retrySavedRouteReadsOriginalKeyWithoutNetwork() {
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int) = throw AssertionError()
            override suspend fun stations(city: City, keyword: String, page: Int) = throw AssertionError()
            override suspend fun detail(route: BusRoute) = throw AssertionError()
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        DatabaseHelper(context, null).use { db ->
            val repo = SQLiteTransitRepository(db)
            val key = RouteKey(Network(City.ZHUHAI.code, "amap"), "fixture", "out")
            val model = LineViewModel(source, repo, SearchKind.ROUTE)
            compose.setContent { FLightTrafficTheme { OnlineDialogs(model, SearchKind.ROUTE, model::close) } }
            compose.runOnIdle { model.openSaved(key) }
            compose.waitUntil(5000) { compose.onAllNodesWithText("重新读取").fetchSemanticsNodes().isNotEmpty() }
            runBlocking {
                val route = BusRoute(key, "测试线路", 100, "57", "测试站1", "测试站30", "06:00", "22:00", "2")
                val stops = (1..30).map { BusStop(StopKey(key.network, "stop$it"), "测试站$it", 100) }
                repo.saveRoute(RouteDetail(route, stops))
            }
            compose.onNodeWithText("重新读取").performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithTag("detailName").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("detailName").assertTextEquals("测试线路")
            compose.onNodeWithText("线路详情").assertIsDisplayed()
            compose.onNodeWithText("线路编号 57").assertDoesNotExist()
            compose.onNodeWithText("更新缓存").assertDoesNotExist()
            compose.onNodeWithText("本地缓存", substring = true).assertDoesNotExist()
            compose.onNodeWithTag("detailDirection").assertTextEquals("起点", "测试站1", "终点", "测试站30")
            compose.onNodeWithText("首班").assertExists()
            compose.onNodeWithText("末班").assertExists()
            compose.onNodeWithText("票价").assertExists()
            compose.onNodeWithTag("routeList").performScrollToNode(hasTestTag("stopCount"))
            compose.onNodeWithText("沿途 30 站").assertIsDisplayed()
            compose.onNodeWithText("站点详情").assertDoesNotExist()
            compose.onNodeWithTag("openStop-29").performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithTag("stationName").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("stationName").assertTextEquals("测试站30")
            compose.onNodeWithContentDescription("返回").performClick()
            compose.onNodeWithContentDescription("返回").performClick()
        }
    }

    @Test
    fun lineSlidesBesideResultsAndShowsCenteredProgress() {
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int) = LinePage(
                listOf(BusRoute(RouteKey(Network(city.code, "fixture"), "1", "out"), "测试线路", 1)),
                hasNext = false,
            )
            override suspend fun stations(city: City, keyword: String, page: Int) = error("未使用")
            override suspend fun detail(route: BusRoute): LineGeometry = awaitCancellation()
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        DatabaseHelper(context, null).use { db ->
            val model = LineViewModel(source, SQLiteTransitRepository(db), SearchKind.ROUTE)
            compose.setContent { FLightTrafficTheme { OnlineDialogs(model, SearchKind.ROUTE, model::close) } }
            compose.runOnIdle { model.open("测试") }
            compose.onNodeWithTag("onlineRow").assertIsDisplayed()
            val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
            compose.mainClock.autoAdvance = false
            try {
                compose.onNodeWithTag("onlineRow").performClick()
                compose.mainClock.advanceTimeBy(PAGE_SLIDE_MS / 2L)
                compose.onNodeWithTag("onlineRow").assertExists()
                compose.onNodeWithContentDescription("返回线路").assertExists()
                compose.onNode(isDialog()).assertDoesNotExist()
            } finally {
                compose.mainClock.autoAdvance = true
            }
            compose.onNodeWithTag("onlineRow").assertDoesNotExist()
            val indicator = compose.onNode(SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate,
            )).fetchSemanticsNode().boundsInRoot
            check((indicator.center - root.center).getDistance() <= 2f)
            compose.onNodeWithContentDescription("返回线路").performClick()
            compose.onNodeWithTag("onlineRow").assertIsDisplayed()
        }
    }

    @Test
    fun returningFromDetailKeepsPositionAndNextPageStartsAtTop() {
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int) = LinePage(
                (1..30).map {
                    val key = RouteKey(Network(city.code, "fixture"), "$page-$it", "out")
                    BusRoute(key, "测试线路$page-$it", 1)
                },
                hasNext = page == 1,
            )

            override suspend fun stations(city: City, keyword: String, page: Int) = error("未使用")
            override suspend fun detail(route: BusRoute) = LineGeometry(RouteDetail(route, emptyList()), emptyList())
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        DatabaseHelper(context, null).use { db ->
            val model = LineViewModel(source, SQLiteTransitRepository(db), SearchKind.ROUTE)
            compose.setContent { FLightTrafficTheme { OnlineDialogs(model, SearchKind.ROUTE, model::close) } }
            compose.runOnIdle { model.open("测试") }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("测试线路1-20"))
            compose.onNodeWithText("测试线路1-20").performClick()
            compose.onNodeWithContentDescription("返回线路").performClick()
            compose.onNodeWithText("测试线路1-20").assertIsDisplayed()
            compose.onNodeWithText("下一页").performClick()
            compose.onNodeWithText("测试线路2-1").assertIsDisplayed()
            compose.onNodeWithContentDescription("返回搜索页").performClick()
        }
    }
}
