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
import com.flight.traffic.feature.home.LineState
import com.flight.traffic.feature.home.OnlineDialogs
import com.flight.traffic.ui.theme.FLightTrafficTheme
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS
import com.flight.traffic.feature.navigation.LocalOnlineFavorites
import com.flight.traffic.feature.favorite.FavoriteViewModel
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class ResultPositionTest {
    @Test
    fun stationResultShowsAddressAndOptionalDistance() {
        val stop = BusStop(StopKey(Network("440400", "fixture"), "1"), "测试站", 1, 22.21, 113.5)
        val addresses = com.flight.traffic.ui.StationAddressState { "金湾区 三灶镇 安基东路" }
        val center = androidx.compose.runtime.mutableStateOf<GeoPoint?>(null)
        compose.setContent {
            FLightTrafficTheme {
                com.flight.traffic.feature.home.StationRow(
                    StationInfo(stop, emptyList()), false, addresses, center.value,
                ) {}
            }
        }
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("金湾区 三灶镇 安基东路").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("stationDistance", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { center.value = GeoPoint(22.2, 113.5) }
        compose.onNodeWithText("1.1km").assertIsDisplayed()
        compose.onNodeWithText("金湾区 三灶镇 安基东路").assertIsDisplayed()
    }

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
            compose.onNodeWithTag("onlineRow").assert(hasText("5路")).performClick()
            compose.waitUntil(5000) { history.state.value.history.singleOrNull()?.keyword == "5路" }
            compose.waitUntil(5000) { compose.onAllNodesWithTag("detailName").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("detailName").assertTextEquals("5路")
            check(runBlocking { repo.route(route.key) }?.route?.name == route.name)
        }
    }

    @Test
    fun savedStationRefreshesOnlyMatchingPlatformAndShowsRouteCountBelowList() {
        val network = Network(City.ZHUHAI.code, "amap")
        val stop = BusStop(StopKey(network, "platform"), "示例站(公交站)", 1L)
        val fresh = stop.copy(updatedAt = 2L, latitude = 22.23, longitude = 113.51)
        val routes = (1..30).map {
            BusRoute(RouteKey(network, "$it", "out"), "${it}路(甲--乙)", 2L, "$it", "甲", "乙")
        } + BusRoute(RouteKey(network, "back", "return"), "1路(乙--甲)", 2L, "1", "乙", "甲")
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int) = error("未使用")
            override suspend fun detail(route: BusRoute) = LineGeometry(RouteDetail(route, listOf(fresh)), emptyList())
            override suspend fun stations(city: City, keyword: String, page: Int): StationPage {
                check(keyword == "示例站")
                val other = fresh.copy(key = StopKey(network, "other"))
                return if (page == 1) StationPage(listOf(StationInfo(other, emptyList())), true)
                else StationPage(listOf(StationInfo(fresh, routes)), false)
            }
        }
        DatabaseHelper(InstrumentationRegistry.getInstrumentation().targetContext, null).use { db ->
            val repo = SQLiteTransitRepository(db)
            runBlocking { repo.saveStop(stop) }
            val model = LineViewModel(source, repo, SearchKind.STOP, onlineAvailable = true)
            compose.setContent {
                FLightTrafficTheme {
                    OnlineDialogs(model, SearchKind.STOP, model::close, stationAddress = { "测试区 测试路" })
                }
            }
            compose.runOnIdle { model.openSaved(stop.key) }
            compose.waitUntil(5000) { model.station.value?.loading == false }
            compose.onNodeWithText("站点详情").assertIsDisplayed()
            compose.onNodeWithTag("stationLocation").assertTextEquals("经度", "113.51000", "纬度", "22.23000")
            compose.onNodeWithTag("stationAddress").assertTextEquals("测试区 测试路")
            compose.onNodeWithText("更新缓存").assertDoesNotExist()
            compose.onNodeWithText("本地缓存", substring = true).assertDoesNotExist()
            compose.onNodeWithText("甲 -- 乙").assertIsDisplayed()
            compose.onAllNodesWithText("甲 - 乙").onFirst().assertIsDisplayed()
            compose.onNodeWithTag("stationList").performScrollToNode(hasTestTag("stationLines"))
            compose.onNodeWithText("途径 30 条线路").assertIsDisplayed()
            check(runBlocking { repo.stop(stop.key) } == fresh)

            compose.onNodeWithText("30路").performClick()
            compose.waitUntil(5000) { model.detail.value?.data != null }
            compose.onNodeWithTag("detailName").assertTextEquals("30路")
            compose.mainClock.autoAdvance = false
            try {
                compose.onNodeWithContentDescription("返回站点").performClick()
                compose.mainClock.advanceTimeBy(PAGE_SLIDE_MS / 2L)
                compose.onNode(isDialog()).assertDoesNotExist()
                compose.onNodeWithText("线路详情").assertExists()
                compose.onNodeWithText("站点详情").assertExists()
            } finally {
                compose.mainClock.autoAdvance = true
            }
            compose.onNodeWithText("途径 30 条线路").assertIsDisplayed()
            compose.onNodeWithContentDescription("返回").performClick()
            compose.onNodeWithText("站点详情").assertDoesNotExist()
        }
    }

    @Test
    fun retrySavedRouteReadsOriginalKeyAndStationFallsBackOnNetworkFailure() {
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int) = throw LineFailure(LineIssue.NETWORK)
            override suspend fun stations(city: City, keyword: String, page: Int) = throw LineFailure(LineIssue.NETWORK)
            override suspend fun detail(route: BusRoute) = throw AssertionError()
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        DatabaseHelper(context, null).use { db ->
            val repo = SQLiteTransitRepository(db)
            val key = RouteKey(Network(City.ZHUHAI.code, "amap"), "fixture", "out")
            val model = LineViewModel(source, repo, SearchKind.ROUTE, onlineAvailable = true)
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
            compose.onNodeWithTag("detailDirection").assertTextEquals("测试站1 - 测试站30")
            compose.onNodeWithText("首班").assertExists()
            compose.onNodeWithText("末班").assertExists()
            compose.onNodeWithText("票价").assertExists()
            compose.onNodeWithTag("routeList").performScrollToNode(hasTestTag("stopCount"))
            compose.onNodeWithText("沿途 30 站").assertIsDisplayed()
            compose.onNodeWithText("站点详情").assertDoesNotExist()
            compose.onNodeWithTag("openStop-29").performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithTag("stationName").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("stationName").assertTextEquals("测试站30")
            compose.onNodeWithText("途径 1 条线路").assertExists()
            compose.onNodeWithText("未能获取最新站点信息", substring = true).assertExists()
            compose.onNodeWithContentDescription("返回").performClick()
            compose.onNodeWithContentDescription("返回").performClick()
        }
    }

    @Test
    fun pairedSearchAndSavedRouteSwitchBothWaysWithoutChangingFavorite() {
        val network = Network(City.ZHUHAI.code, "amap")
        val out = BusRoute(RouteKey(network, "a", "甲 → 乙"), "1路(甲--乙)", 1, "1", "甲", "乙")
        val back = BusRoute(RouteKey(network, "b", "乙 → 甲"), "1路(乙--甲)", 1, "1", "乙", "甲")
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int) = LinePage(listOf(out, back), false)
            override suspend fun stations(city: City, keyword: String, page: Int) = error("未使用")
            override suspend fun detail(route: BusRoute) = LineGeometry(RouteDetail(route, emptyList()), emptyList())
        }
        DatabaseHelper(InstrumentationRegistry.getInstrumentation().targetContext, null).use { db ->
            val repo = SQLiteTransitRepository(db)
            val model = LineViewModel(source, repo, SearchKind.ROUTE, onlineAvailable = true)
            val favorites = FavoriteViewModel(repo, network)
            compose.setContent {
                CompositionLocalProvider(LocalOnlineFavorites provides favorites) {
                    FLightTrafficTheme { OnlineDialogs(model, SearchKind.ROUTE, model::close) }
                }
            }
            compose.runOnIdle { model.open("1") }
            compose.onAllNodesWithTag("onlineRow").assertCountEquals(1)
            compose.onNodeWithText("甲 -- 乙").performClick()
            compose.waitUntil(5000) { model.detail.value?.cached == true }
            compose.waitUntil(5000) { !favorites.state.value.busy }
            compose.onNodeWithContentDescription("查看线路地图").performClick()
            compose.onNodeWithText("暂无可用地图坐标").assertIsDisplayed()
            val sheet = compose.onNodeWithTag("mapSheet")
            val header = compose.onNodeWithTag("mapSheetHeader").getUnclippedBoundsInRoot()
            check(sheet.getUnclippedBoundsInRoot().top == header.bottom)
            compose.onNodeWithContentDescription("返回线路").performClick()
            sheet.assertDoesNotExist()
            compose.onNodeWithContentDescription("收藏").performClick()
            compose.waitUntil(5000) { back.key in favorites.state.value }
            compose.onNodeWithContentDescription("返回线路").performClick()
            check(runBlocking { repo.route(back.key) } == null)
            compose.runOnIdle { model.openSaved(out.key) }
            compose.waitUntil(5000) { model.detail.value?.reverse?.key == back.key }
            compose.onNodeWithContentDescription("切换方向").performClick()
            compose.waitUntil(5000) { model.detail.value?.data?.detail?.route?.key == back.key }
            check(model.detail.value?.offline == false)
            compose.onNodeWithContentDescription("取消收藏").assertIsOn()
            compose.onNodeWithTag("detailDirection").assertTextEquals("乙 -- 甲")
            compose.onNodeWithContentDescription("切换方向").performClick()
            compose.waitUntil(5000) { model.detail.value?.data?.detail?.route?.key == out.key }
            check(runBlocking { repo.favoriteRoutes(network).single().key } == out.key)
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
    fun stationAppendRetainsRowsOnFailureAndDeduplicatesOnRetry() {
        val calls = mutableListOf<Int>()
        val source = object : LineSearch {
            override suspend fun search(city: City, keyword: String, page: Int) = error("未使用")
            override suspend fun detail(route: BusRoute) = error("未使用")
            override suspend fun stations(city: City, keyword: String, page: Int): StationPage {
                calls += page
                if (calls.size == 2) throw LineFailure(LineIssue.NETWORK)
                val rows = (1..page).map {
                    val stop = BusStop(StopKey(Network(city.code, "fixture"), "$it"), "站$it", 1)
                    StationInfo(stop, emptyList())
                }
                return StationPage(rows, page == 1)
            }
        }
        DatabaseHelper(InstrumentationRegistry.getInstrumentation().targetContext, null).use { db ->
            val model = LineViewModel(source, SQLiteTransitRepository(db), SearchKind.STOP)
            fun query() = model.state.value as LineState.Query
            compose.runOnIdle { model.open("站") }
            compose.waitUntil(5000) { query().result != null }
            compose.runOnIdle { model.loadMore() }
            compose.waitUntil(5000) { query().appendFailure != null }
            check((query().result as StationPage).stations.size == 1)
            compose.runOnIdle { model.loadMore() }
            compose.waitUntil(5000) { query().page == 2 }
            compose.runOnIdle { model.loadMore() }
            check(calls == listOf(1, 2, 2))
            check((query().result as StationPage).stations.map { it.stop.name } == listOf("站1", "站2"))
        }
    }

    @Test
    fun returningFromDetailKeepsPositionAndScrollingAppendsResults() {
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
            compose.setContent { FLightTrafficTheme { OnlineDialogs(model, SearchKind.ROUTE, inlineResults = true) } }
            compose.runOnIdle { model.open("测试") }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("测试线路1-20"))
            compose.onNodeWithText("测试线路1-20").performClick()
            compose.onNodeWithContentDescription("返回线路").performClick()
            compose.onNodeWithText("测试线路1-20").assertIsDisplayed()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("测试线路1-30"))
            compose.onNodeWithText("下一页").assertDoesNotExist()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("测试线路2-1"))
            compose.onNodeWithText("测试线路2-1").assertIsDisplayed()
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            compose.onNodeWithText("测试线路1-1").assertIsDisplayed()
            compose.onNodeWithContentDescription("返回搜索页").assertDoesNotExist()
        }
    }
}
