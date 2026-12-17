package com.flight.traffic

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.TransitRepository
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS
import com.flight.traffic.feature.navigation.TrafficNavHost
import com.flight.traffic.feature.search.SearchViewModel
import com.flight.traffic.ui.theme.FLightTrafficTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class UnifiedSearchTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()
    private val network = Network("440400", "amap")
    private var db: DatabaseHelper? = null

    private fun isolated(
        prepare: (SQLiteTransitRepository) -> TransitRepository = { it },
    ): SQLiteTransitRepository {
        assumeTrue(BuildConfig.WITH_AMAP)
        val helper = DatabaseHelper(compose.activity, null)
        db = helper
        val repo = SQLiteTransitRepository(helper)
        val repository = prepare(repo)
        compose.runOnUiThread {
            compose.activity.setContent {
                FLightTrafficTheme {
                    // A separate back stack entry isolates all ViewModels from the installed app.
                    NavHost(rememberNavController(), startDestination = "fixture") {
                        composable("fixture") {
                            val search = viewModel { SearchViewModel(repo, SearchCatalog(repo, network, false)) }
                            TrafficNavHost(search, repository, network)
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        return repo
    }

    @After
    fun close() { db?.close() }

    private fun waitNode(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        val nodes = compose.onAllNodes(matcher)
        compose.waitUntil(30000) { nodes.fetchSemanticsNodes().isNotEmpty() }
        return nodes[0]
    }

    private fun click(label: String) {
        waitNode(hasText(label) and hasClickAction()).performClick()
    }

    @Test
    fun favoriteDetailsSlideInWithoutOpeningAnotherWindow() {
        val stop = BusStop(StopKey(network, "fixture"), "示例站", 1)
        val route = BusRoute(RouteKey(network, "fixture", "out"), "示例线路(甲--乙)", 1)
        isolated { repo ->
            runBlocking {
                val key = repo.saveRoute(RouteDetail(route, listOf(stop)))
                repo.setFavorite(key, true)
                repo.setFavorite(stop.key, true)
            }
            // Hold the station at its initial loading frame without contacting the SDK.
            object : TransitRepository by repo {
                override suspend fun stop(key: StopKey): BusStop? = kotlinx.coroutines.awaitCancellation()
            }
        }
        click("收藏")
        fun checkTransition(name: String, title: String) {
            val item = waitNode(hasText(name) and hasClickAction())
            compose.waitForIdle()
            compose.mainClock.autoAdvance = false
            try {
                item.performClick()
                compose.mainClock.advanceTimeBy(PAGE_SLIDE_MS / 2L)
                compose.onNode(isDialog()).assertDoesNotExist()
                compose.onNodeWithText(title).assertExists()
                compose.onNode(hasText(name) and hasClickAction()).assertExists()
            } finally {
                compose.mainClock.autoAdvance = true
            }
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithContentDescription("返回").performClick()
            compose.onNode(hasText(name) and hasClickAction()).assertIsDisplayed()
        }
        checkTransition("示例线路", "线路详情")
        compose.onNodeWithContentDescription("站点（1）").performClick()
        checkTransition(stop.name, "站点详情")
    }

    @Test
    fun cleanupRequiresConfirmation() {
        val repo = isolated()
        val stop = BusStop(StopKey(network, "test"), "待清理的测试站", 1)
        runBlocking { repo.saveStop(stop) }
        click("设置")
        waitNode(hasText("数据")).performScrollTo().performClick()
        waitNode(hasText("线路数量"))
        waitNode(hasText("站点数量"))
        waitNode(hasText("需核对数量"))
        waitNode(hasText("清理过期缓存")).performScrollTo().performClick()
        click("取消")
        runBlocking { assertEquals(stop, repo.stop(stop.key)) }
        click("清理过期缓存")
        click("确认清理")
        waitNode(hasText("已清理 1 条线路或站点记录"))
        runBlocking { assertNull(repo.stop(stop.key)) }
    }

    @Test
    fun authorizedUnifiedFlow() {
        assumeTrue(BuildConfig.HAS_MAP_KEY && InstrumentationRegistry.getArguments().getString("unifiedProbe") == "yes")
        val repo = isolated()
        click("出行")
        click("搜索")
        val input = compose.onNode(hasSetTextAction())
        input.performTextReplacement("1路")
        input.performImeAction()
        compose.onNodeWithText("同意并查询").assertDoesNotExist()
        waitNode(hasTestTag("onlineRow")).performClick()
        waitNode(hasTestTag("detailName"))
        waitNode(hasContentDescription("收藏")).performClick()
        waitNode(hasContentDescription("取消收藏"))
        waitNode(hasContentDescription("返回线路") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("返回搜索页").performClick()
        compose.onNodeWithContentDescription("返回出行页").performClick()
        click("收藏")
        val route = runBlocking { repo.favoriteRoutes(network).single() }
        waitNode(hasText(route.name.routeDisplayName()) and hasClickAction()).performScrollTo().performClick()
        waitNode(hasTestTag("detailName"))
        compose.onNodeWithText("更新缓存").assertDoesNotExist()
        runBlocking { assertEquals(route.updatedAt, repo.favoriteRoutes(network).single().updatedAt) }
        waitNode(hasContentDescription("返回") and hasClickAction()).performClick()
        click("出行")
        click("搜索")
        compose.onNodeWithContentDescription("查站点").performClick()
        input.performTextReplacement("香洲")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.onNodeWithText("同意并查询").assertDoesNotExist()
        waitNode(hasTestTag("stationRow")).performClick()
        waitNode(hasContentDescription("收藏")).performClick()
        waitNode(hasContentDescription("取消收藏"))
        waitNode(hasContentDescription("返回") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("返回搜索页").performClick()
        compose.onNodeWithContentDescription("返回出行页").performClick()
        val stop = runBlocking { repo.favoriteStops(network).single() }
        click("收藏")
        compose.onNodeWithContentDescription("站点（1）").performClick()
        click(stop.name)
        waitNode(hasTestTag("stationName"))
        compose.onNodeWithText("更新缓存").assertDoesNotExist()
        runBlocking { assertTrue(repo.favoriteStops(network).single().updatedAt > stop.updatedAt) }
        waitNode(hasContentDescription("取消收藏")).performClick()
        waitNode(hasContentDescription("收藏"))
        waitNode(hasContentDescription("返回") and hasClickAction()).performClick()
        runBlocking {
            assertTrue(repo.favoriteStops(network).isEmpty())
            assertEquals(listOf(SearchKind.STOP, SearchKind.ROUTE), repo.history(network.city).map { it.kind })
        }
        click("出行")
        click("搜索")
        compose.onNodeWithText("全部记录").performScrollTo().performClick()
        waitNode(hasText("1路")).performScrollTo().performTouchInput { longClick() }
        click("删除")
        waitNode(hasText(stop.name)).performScrollTo().performTouchInput { longClick() }
        click("删除")
        compose.waitUntil(5000) { runBlocking { repo.history(network.city).isEmpty() } }
    }
}
