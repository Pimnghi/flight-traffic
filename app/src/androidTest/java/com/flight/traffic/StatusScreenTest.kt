package com.flight.traffic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.model.Network
import com.flight.traffic.domain.model.StopKey
import com.flight.traffic.feature.favorite.FavoriteScreen
import com.flight.traffic.feature.favorite.FavoriteState
import com.flight.traffic.ui.theme.FLightTrafficTheme
import org.junit.Rule
import org.junit.Test

class StatusScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun narrowDarkStationCardOnlyOpensDetails() {
        val stop = BusStop(StopKey(Network("test", "fixture"), "01"), "测试滨海公园东站", 1, 22.2, 113.5)
        val actions = mutableListOf<String>()
        var requests = 0
        val addresses = com.flight.traffic.ui.StationAddressState { requests++; "金湾区 三灶镇 安基东路" }
        val shown = mutableStateOf(true)
        compose.setContent {
            if (!shown.value) return@setContent
            val density = Density(LocalDensity.current.density, 1.5f)
            CompositionLocalProvider(LocalDensity provides density) {
                FLightTrafficTheme(darkTheme = true) {
                    Box(Modifier.width(320.dp)) {
                        FavoriteScreen(
                            FavoriteState(stops = listOf(stop)), false,
                            onOpen = { actions += "open" },
                            onReload = {},
                            addresses = addresses,
                        )
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("站点（1）").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("金湾区 三灶镇 安基东路").fetchSemanticsNodes().isNotEmpty()
        }
        val tabs = compose.onNodeWithTag("favoriteTabs").getUnclippedBoundsInRoot()
        val card = compose.onNodeWithTag("stationRow").getUnclippedBoundsInRoot()
        check(tabs.left == card.left && tabs.right == card.right)
        check(tabs.bottom < card.top && tabs.top > compose.onNodeWithText("收藏").getUnclippedBoundsInRoot().bottom)
        compose.onNodeWithTag("stationDistance", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { shown.value = false }
        compose.onNodeWithText(stop.name).assertDoesNotExist()
        compose.runOnIdle {
            addresses.retain(listOf(stop))
            shown.value = true
        }
        compose.onNodeWithContentDescription("站点（1）").performClick()
        compose.onNodeWithText("金湾区 三灶镇 安基东路").assertIsDisplayed()
        compose.runOnIdle { org.junit.Assert.assertEquals(1, requests) }
        compose.onNodeWithText(stop.name).performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("取消收藏").assertDoesNotExist()
        compose.runOnIdle { org.junit.Assert.assertEquals(listOf("open"), actions) }
    }

    @Test
    fun darkModeRetryShowsLoadingThenEmpty() {
        val state = mutableStateOf(FavoriteState(failed = true))
        compose.setContent {
            FLightTrafficTheme(darkTheme = true) {
                FavoriteScreen(state.value, false, {}, { state.value = FavoriteState(busy = true) })
            }
        }
        compose.onNodeWithText("重新加载").performClick()
        compose.onNodeWithText("正在更新收藏…").assertIsDisplayed()
        compose.onNodeWithText("重新加载").assertDoesNotExist()
        compose.runOnIdle { state.value = FavoriteState() }
        compose.onNodeWithText("正在更新收藏…").assertDoesNotExist()
        compose.onNodeWithContentDescription("站点（0）").performClick()
        compose.onNodeWithText("暂无收藏站点").assertIsDisplayed()
    }

    @Test
    fun directFavoriteSwitchSkipsStopsInBothDirections() {
        compose.setContent { FLightTrafficTheme { FavoriteScreen(FavoriteState(), false, {}, {}) } }
        fun switchTo(label: String) {
            compose.mainClock.autoAdvance = false
            try {
                compose.onNodeWithContentDescription("$label（0）").performClick()
                compose.mainClock.advanceTimeBy(160)
                compose.onNodeWithText("暂无收藏站点").assertDoesNotExist()
            } finally {
                compose.mainClock.autoAdvance = true
            }
            compose.onNodeWithText("暂无收藏$label").assertIsDisplayed()
        }
        switchTo("方案")
        switchTo("线路")
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.onNodeWithText("暂无收藏站点").assertIsDisplayed()
    }

    @Test
    fun favoriteSliderPreviewsThenSnapsWithoutChangingPageDuringDrag() {
        compose.setContent { FLightTrafficTheme { FavoriteScreen(FavoriteState(), false, {}, {}) } }
        val routes = compose.onNodeWithContentDescription("线路（0）")
        val stops = compose.onNodeWithContentDescription("站点（0）")
        compose.onNodeWithTag("favoriteTabs").assertHeightIsEqualTo(44.dp)
        compose.onNodeWithTag("favoriteIndicator", useUnmergedTree = true).assertHeightIsEqualTo(38.5.dp)
        listOf("线路", "站点", "方案").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        routes.performTouchInput {
            down(center)
            moveBy(androidx.compose.ui.geometry.Offset(width * 1.12f, 0f))
        }
        stops.assertIsSelected()
        compose.onNodeWithText("暂无收藏线路").assertIsDisplayed()
        routes.performTouchInput { up() }
        stops.assertIsSelected()
        compose.onNodeWithText("暂无收藏站点").assertIsDisplayed()
    }

    @Test
    fun restorationKeepsSelectedFavoriteTab() {
        fun assertCentered(label: String) {
            val center = compose.onRoot().fetchSemanticsNode().boundsInRoot.center
            val actual = compose.onNodeWithText(label).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.center
            org.junit.Assert.assertEquals(center.x, actual.x, 1f)
            org.junit.Assert.assertEquals(center.y, actual.y, 1f)
        }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            FLightTrafficTheme { FavoriteScreen(FavoriteState(), false, {}, {}) }
        }
        compose.onNodeWithContentDescription("站点（0）").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription("站点（0）").assertIsSelected()
        assertCentered("暂无收藏站点")
        compose.onNodeWithContentDescription("方案（0）").performClick().assertIsSelected()
        assertCentered("暂无收藏方案")
        compose.onNodeWithContentDescription("线路（0）").performClick().assertIsSelected()
        assertCentered("暂无收藏线路")
    }
}
