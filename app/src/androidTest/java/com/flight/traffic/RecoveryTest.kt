package com.flight.traffic

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.data.repository.TransitSearch
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.*
import com.flight.traffic.feature.nearby.NearbyViewModel
import com.flight.traffic.feature.transfer.TransferScreen
import com.flight.traffic.feature.transfer.TransferViewModel
import com.flight.traffic.ui.theme.FLightTrafficTheme
import androidx.lifecycle.viewModelScope
import com.flight.traffic.feature.search.Results
import com.flight.traffic.feature.search.SearchViewModel
import kotlinx.coroutines.cancel
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class RecoveryTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun historyExpandsInBatchesAndReturnsToFive() {
        DatabaseHelper(compose.activity, null).use { db ->
            val repo = SQLiteTransitRepository(db)
            val network = Network("test", "fixture")
            runBlocking {
                repeat(101) { repo.recordSearch(network.city, SearchKind.STOP, "站$it") }
            }
            val model = SearchViewModel(repo, SearchCatalog(repo, network, false))
            fun awaitSize(count: Int) = compose.waitUntil(5000) { model.state.value.history.size == count }
            awaitSize(5)
            compose.runOnIdle { model.showFullHistory(true) }
            awaitSize(50)
            compose.runOnIdle { model.loadMoreHistory() }
            awaitSize(100)
            compose.runOnIdle { model.loadMoreHistory() }
            awaitSize(101)
            assertFalse(model.state.value.moreHistory)
            assertEquals(101, model.state.value.history.distinctBy { it.id }.size)
            compose.runOnIdle {
                model.showFullHistory(false)
                assertEquals(5, model.state.value.history.size)
                model.viewModelScope.cancel()
            }
        }
    }

    @Test
    fun resetDiscardsLateSearchWithoutWritingHistory() {
        DatabaseHelper(compose.activity, null).use { db ->
            val network = Network("test", "fixture")
            lateinit var pending: Continuation<List<BusRoute>>
            val recorded = mutableListOf<String>()
            val repo = object : TransitRepository by SQLiteTransitRepository(db) {
                override suspend fun history(city: String, limit: Int?) = emptyList<HistoryEntry>()
                override suspend fun recordSearch(city: String, kind: SearchKind, keyword: String, target: TransitKey?) {
                    recorded += keyword
                }
                override suspend fun searchRoutes(network: Network, keyword: String): List<BusRoute> =
                    if (keyword == "旧") suspendCoroutine { pending = it } else emptyList()
            }
            val model = SearchViewModel(repo, SearchCatalog(repo, network, false))
            compose.runOnIdle {
                model.submit(SearchKind.ROUTE, "旧")
                model.reset()
                pending.resume(emptyList())
                assertEquals(Results.Idle, model.state.value.results)
                model.submit(SearchKind.ROUTE, "新")
            }
            compose.runOnIdle {
                assertEquals(listOf("新"), recorded)
                model.viewModelScope.cancel()
            }
        }
    }

    @Test
    fun disabledLocationKeepsBothStationSearchFieldsUsable() {
        DatabaseHelper(compose.activity, null).use { db ->
            val catalog = SearchCatalog(SQLiteTransitRepository(db), Network("440400", "fixture"), false)
            val model = TransferViewModel(catalog)
            compose.runOnUiThread {
                compose.activity.setContent {
                    FLightTrafficTheme {
                        TransferScreen(model, demo = false, onBack = {}) { content ->
                            content(NearbyStatus.LocationDisabled) {}
                        }
                    }
                }
            }
            for (title in listOf("选择起点站", "选择终点站")) {
                compose.onNodeWithText(title).performClick()
                compose.onNodeWithText("打开系统设置").assertDoesNotExist()
                compose.onNodeWithContentDescription("打开系统设置").assertHasClickAction()
                compose.onNodeWithText("系统定位已关闭，请开启后重试").assertIsDisplayed()
                compose.onNode(hasSetTextAction()).performTextInput("香")
                compose.onNodeWithText("系统定位已关闭，请开启后重试").assertDoesNotExist()
                compose.onNodeWithContentDescription("返回").performClick()
            }
        }
    }

    @Test
    fun transferRetriesOnlyFailedPageAndKeepsDistinctPlatforms() {
        val network = Network("440400", "fixture")
        fun station(id: String, lat: Double) = StationInfo(
            BusStop(StopKey(network, id), "测试广场", 1, lat, 113.5), emptyList(),
        )
        val first = station("a", 22.2)
        val second = station("b", 22.3)
        val firstPage = List(20) { station("platform-$it", 22.2 + it * 0.001) } + first
        val pages = mutableListOf<Int>()
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int) = error("不应查询线路")
            override suspend fun detail(route: BusRoute) = error("不应查询详情")
            override suspend fun stations(city: City, keyword: String, page: Int): StationPage {
                pages += page
                if (page == 1) return StationPage(firstPage, true)
                if (pages.size == 2) throw LineFailure(LineIssue.NETWORK)
                return StationPage(listOf(first, second), false)
            }
        }
        DatabaseHelper(compose.activity, null).use { db ->
            val catalog = SearchCatalog(SQLiteTransitRepository(db), network, false)
            var firstAddressCalls = 0
            val model = TransferViewModel(catalog, TransitPlanner { _, _ -> emptyList() }, online = source,
                stationAddress = {
                    if (it.latitude == 22.2) firstAddressCalls++
                    "金湾区 三灶镇 安基东路"
                })
            compose.runOnUiThread {
                compose.activity.setContent {
                    FLightTrafficTheme {
                        TransferScreen(model, demo = false, onBack = {}) { content ->
                            content(NearbyStatus.Ready(listOf(NearbyStop(first.stop, 120, emptyList()),
                                NearbyStop(second.stop, 240, emptyList())), GeoPoint(22.2, 113.5))) {}
                        }
                    }
                }
            }
            compose.onNodeWithText("选择起点站").performClick()
            compose.onNodeWithText("使用当前位置").assertDoesNotExist()
            compose.onNodeWithText("附近站点").assertIsDisplayed()
            compose.onNodeWithText("240m").assertIsDisplayed()
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("金湾区 三灶镇 安基东路").fetchSemanticsNodes().size == 2
            }
            val row = compose.onAllNodesWithTag("nearbyName")[0].fetchSemanticsNode().boundsInRoot
            val distance = compose.onNodeWithText("120m", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertEquals(row.center.y, distance.center.y, 1f)
            compose.onNodeWithText("120m").performClick()
            compose.onNodeWithText("选择终点站").performClick()
            compose.onNodeWithContentDescription("返回").performClick()
            compose.onNodeWithText("测试广场").performClick()
            compose.onNode(hasSetTextAction()).performTextInput("测试")
            compose.waitUntil(5_000) { model.state.value.matches.size == firstPage.size }
            compose.onNodeWithText("120m").assertDoesNotExist()
            compose.onNode(hasSetTextAction()).performTextClearance()
            compose.onNodeWithText("120m").assertIsDisplayed()
            compose.runOnIdle {
                assertEquals(listOf(1), pages)
                pages.clear()
            }
            compose.onNode(hasSetTextAction()).performTextInput("测")
            compose.waitUntil(5_000) { model.state.value.matches.size == firstPage.size }
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("金湾区 三灶镇 安基东路").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("0m").assertIsDisplayed()
            val callsBeforeScroll = compose.runOnIdle { firstAddressCalls }
            compose.runOnIdle { assertEquals(listOf(1), pages) }
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(firstPage.lastIndex)
            compose.waitUntil(5_000) { model.state.value.failed }
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            compose.onNode(hasText("0m") and hasText("金湾区 三灶镇 安基东路")).assertIsDisplayed()
            compose.runOnIdle { assertEquals(callsBeforeScroll, firstAddressCalls) }
            assertEquals(firstPage.size, model.state.value.matches.size)
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(firstPage.size)
            compose.onNodeWithText("重新加载").performScrollTo().performClick()
            compose.onNodeWithText("加载更多站点").assertDoesNotExist()
            compose.waitUntil(5_000) { model.state.value.matches.size == firstPage.size + 1 }
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(firstPage.size)
            compose.onAllNodesWithTag("transferChoice").onLast().performClick()
            compose.runOnIdle {
                assertEquals(listOf(1, 2, 2), pages)
                assertEquals(second.stop, model.state.value.start)
            }
        }
    }

    @Test
    fun activityRecreationKeepsUnsubmittedStationInput() {
        compose.onNodeWithText("搜索").performClick()
        compose.onNodeWithContentDescription("查站点").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("测试站点")
        compose.waitForIdle()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(5000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("查站点").assertIsSelected()
        compose.onNode(hasSetTextAction()).assertTextContains("测试站点")
    }

    @Test
    fun permissionLossCancelsPendingFixAndAllowsRetry() {
        DatabaseHelper(compose.activity, null).use { db ->
            val repo = SQLiteTransitRepository(db)
            val catalog = SearchCatalog(repo, Network("440400", "fixture"), false)
            var calls = 0
            var cancelled = false
            val model = NearbyViewModel(catalog, repo) {
                when (++calls) {
                    1 -> try { awaitCancellation() } finally { cancelled = true }
                    2 -> throw SecurityException()
                    else -> NearbyStatus.LocationDisabled
                }
            }
            compose.runOnIdle {
                model.refresh()
                model.refresh()
                assertEquals(1, calls)
                model.denied()
            }
            compose.runOnIdle {
                assertTrue(cancelled)
                assertEquals(NearbyStatus.PermissionRequired, model.state.value)
                model.refresh()
                assertEquals(NearbyStatus.PermissionRequired, model.state.value)
                model.refresh()
                assertEquals(NearbyStatus.LocationDisabled, model.state.value)
            }
        }
    }

    @Test
    fun networkFailureFallsBackToCacheOnlyOnFirstPage() = runBlocking {
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int): LinePage =
                throw LineFailure(LineIssue.NETWORK)
            override suspend fun stations(city: City, keyword: String, page: Int) = error("未使用")
            override suspend fun detail(route: BusRoute) = error("未使用")
        }
        DatabaseHelper(compose.activity, null).use { db ->
            val repo = SQLiteTransitRepository(db)
            val search = TransitSearch(source, repo, City.ZHUHAI)
            val key = RouteKey(search.network, "fixture", "out")
            val route = BusRoute(key, "测试线路", 100)
            repo.saveRoute(RouteDetail(route, emptyList()))
            val first = search.load(SearchKind.ROUTE, "测试", 1, false)
            assertTrue(first.local)
            assertEquals(LineIssue.NETWORK, first.failure?.issue)
            assertEquals(listOf(route), (first.result as LinePage).routes)
            val next = search.load(SearchKind.ROUTE, "测试", 2, false)
            assertNull(next.result)
            assertEquals(LineIssue.NETWORK, next.failure?.issue)
        }
    }
}
