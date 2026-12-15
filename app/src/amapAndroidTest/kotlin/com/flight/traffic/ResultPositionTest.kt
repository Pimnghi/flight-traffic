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
import org.junit.Rule
import org.junit.Test

class ResultPositionTest {
    @get:Rule
    val compose = createComposeRule()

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
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(20)
            compose.onNodeWithText("测试线路1-20").performClick()
            compose.onNodeWithText("返回线路").performClick()
            compose.onNodeWithText("测试线路1-20").assertIsDisplayed()
            compose.onNodeWithText("下一页").performClick()
            compose.onNodeWithText("测试线路2-1").assertIsDisplayed()
            compose.onNodeWithText("关闭").performClick()
        }
    }
}
