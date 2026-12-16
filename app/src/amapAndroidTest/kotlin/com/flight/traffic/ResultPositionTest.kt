package com.flight.traffic

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.*
import com.flight.traffic.feature.home.LineViewModel
import com.flight.traffic.feature.home.OnlineDialogs
import com.flight.traffic.ui.theme.FLightTrafficTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class ResultPositionTest {
    @get:Rule
    val compose = createComposeRule()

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
            compose.setContent { FLightTrafficTheme { OnlineDialogs(model, SearchKind.ROUTE) } }
            compose.runOnIdle { model.openSaved(key) }
            compose.waitUntil(5000) { compose.onAllNodesWithText("重新读取").fetchSemanticsNodes().isNotEmpty() }
            runBlocking {
                repo.saveRoute(RouteDetail(BusRoute(key, "测试线路", 100, "57"), emptyList()))
            }
            compose.onNodeWithText("重新读取").performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithText("线路编号 57").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("detailName").assertTextEquals("测试线路")
            compose.onNodeWithContentDescription("返回").performClick()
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
            compose.setContent { FLightTrafficTheme { OnlineDialogs(model, SearchKind.ROUTE) } }
            compose.runOnIdle { model.load("测试", 1) }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("测试线路1-20"))
            compose.onNodeWithText("测试线路1-20").performClick()
            compose.onNodeWithContentDescription("返回线路").performClick()
            compose.onNodeWithText("测试线路1-20").assertIsDisplayed()
            compose.onNodeWithText("下一页").performClick()
            compose.onNodeWithText("测试线路2-1").assertIsDisplayed()
            compose.onNodeWithText("关闭").performClick()
        }
    }
}
