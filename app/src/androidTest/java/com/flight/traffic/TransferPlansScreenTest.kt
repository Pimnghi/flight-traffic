package com.flight.traffic

import androidx.compose.ui.test.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.domain.model.Network
import com.flight.traffic.feature.favorite.FavoriteViewModel
import com.flight.traffic.feature.navigation.LocalOnlineFavorites
import kotlinx.coroutines.runBlocking
import com.flight.traffic.domain.repository.*
import com.flight.traffic.feature.transfer.TransferPlansScreen
import com.flight.traffic.ui.theme.FLightTrafficTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class TransferPlansScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun saveSwitchAndRemovePlan() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        DatabaseHelper(context, null).use { helper ->
            val repo = SQLiteTransitRepository(helper)
            val network = Network("440400", "amap")
            val model = FavoriteViewModel(repo, network)
            val points = listOf(GeoPoint(22.2, 113.5), GeoPoint(22.3, 113.5))
            val plan = TransitPlan(12, 80, listOf(TransitLeg("测试", "甲", "乙", points.first(), points.last(), true)),
                listOf(TransitSegment(false, points)), "起点站", "终点站", true)
            compose.setContent {
                CompositionLocalProvider(LocalOnlineFavorites provides model) {
                    FLightTrafficTheme {
                        TransferPlansScreen(listOf(plan, plan.copy(destination = "丙")), {}) {}
                    }
                }
            }
            compose.waitUntil(5000) { !model.state.value.busy }
            compose.onNodeWithContentDescription("收藏方案").performClick()
            compose.waitUntil(5000) { model.state.value.plans == listOf(plan) }
            compose.onNodeWithContentDescription("取消收藏方案").assertIsOn()
            compose.onNodeWithText("方案 2").performClick()
            compose.onNodeWithContentDescription("收藏方案").assertIsOff()
            compose.onNodeWithText("方案 1").performClick()
            compose.onNodeWithContentDescription("取消收藏方案").performClick()
            compose.waitUntil(5000) { !model.state.value.busy }
            assertTrue(runBlocking { repo.favoritePlans(network) }.isEmpty())
        }
    }

    @Test
    fun timelineSwitchesAndMapUsesSelectedPlan() {
        val legs = listOf(TransitLeg("测试甲线(甲站--乙站)", "甲站", "乙站"), TransitLeg("测试乙线", "丙站", "丁站"))
        val segment = TransitSegment(false, listOf(GeoPoint(22.2, 113.5), GeoPoint(22.3, 113.5)))
        val first = TransitPlan(
            30, 300, legs.map { it.copy(walkBefore = true) }, listOf(segment),
            origin = "出发地", destination = "目的地", walkAfter = true,
        )
        val second = TransitPlan(20, 100, legs.take(1), listOf(segment))
        var opened: TransitPlan? = null
        val mapSizes = mutableSetOf<IntSize>()
        var returned = false
        compose.setContent {
            FLightTrafficTheme {
                TransferPlansScreen(listOf(first, second, second.copy(segments = emptyList())), { returned = true }) {
                    androidx.compose.runtime.SideEffect { opened = it }
                    Box(Modifier.fillMaxSize().onSizeChanged { size -> mapSizes.add(size) })
                }
            }
        }
        compose.onNodeWithText("出行方案").assertIsDisplayed()
        compose.onNodeWithTag("planMetrics").assertTextEquals("预计时间", "30 分钟", "换乘次数", "1 次", "步行距离", "300 米")
        compose.onAllNodesWithText("步行").assertCountEquals(3)
        compose.onNodeWithText("测试甲线").assertExists()
        compose.onNodeWithText("1").assertDoesNotExist()
        compose.onNodeWithText("起点").assertExists()
        compose.onNodeWithText("终点").assertExists()
        compose.onAllNodesWithText("上车").assertCountEquals(2)
        compose.onAllNodesWithText("下车").assertCountEquals(2)
        val heights = listOf("出发地", "甲站", "乙站", "丙站", "丁站", "目的地").map {
            compose.onNodeWithText(it).getUnclippedBoundsInRoot().top
        }
        assertTrue(heights.zipWithNext().all { (a, b) -> a < b })
        compose.onNodeWithTag("planPager").performTouchInput { swipeLeft() }
        compose.onNodeWithText("方案 2").assertIsSelected()
        compose.onNodeWithText("步行").assertDoesNotExist()
        val secondPage = hasAnyAncestor(hasTestTag("planPage1"))
        compose.onNode(secondPage and hasText("起点 · 上车")).assertExists()
        compose.onNode(secondPage and hasText("下车 · 终点")).assertExists()
        compose.onNode(secondPage and hasTestTag("planMetrics")).assertTextEquals("预计时间", "20 分钟", "换乘次数", "0 次", "步行距离", "100 米")
        compose.onNodeWithText("测试乙线").assertDoesNotExist()
        val map = compose.onNodeWithContentDescription("查看出行方案地图")
        if (BuildConfig.HAS_MAP_KEY) {
            map.performClick()
            compose.runOnIdle { assertSame(second, opened) }
            val sheet = compose.onNodeWithTag("mapSheet")
            val handle = compose.onNodeWithContentDescription("收起方案地图")
            val header = compose.onNodeWithTag("mapSheetHeader").getUnclippedBoundsInRoot()
            val initial = sheet.getUnclippedBoundsInRoot()
            assertEquals(header.left, initial.left)
            assertEquals(header.right, initial.right)
            assertEquals(header.bottom, initial.top)
            assertEquals(compose.onRoot().getUnclippedBoundsInRoot().bottom, initial.bottom)
            handle.performTouchInput { swipe(center, center.copy(y = center.y + 100f)) }
            val resized = sheet.getUnclippedBoundsInRoot()
            assertTrue(resized.top > header.bottom)
            compose.runOnIdle { assertEquals(1, mapSizes.size) }
            handle.performClick()
            sheet.assertDoesNotExist()
            map.performClick()
            assertEquals(header.bottom, sheet.getUnclippedBoundsInRoot().top)
            handle.performTouchInput { swipe(center, center.copy(y = center.y + 100f)) }
            handle.performTouchInput { swipe(center, center.copy(y = -200f)) }
            assertEquals(header.bottom, sheet.getUnclippedBoundsInRoot().top)
            compose.runOnIdle { assertEquals(1, mapSizes.size) }
            handle.performClick()
            sheet.assertDoesNotExist()
            compose.onNodeWithText("方案 2").assertIsSelected()
        }
        compose.onNodeWithText("方案 3").performClick()
        map.assertIsNotEnabled()
        compose.onNodeWithTag("planPager").performTouchInput { swipeRight() }
        compose.onNodeWithText("方案 2").assertIsSelected()
        compose.onNodeWithContentDescription("返回出行规划").performClick()
        compose.runOnIdle { assertTrue(returned) }
    }
}
