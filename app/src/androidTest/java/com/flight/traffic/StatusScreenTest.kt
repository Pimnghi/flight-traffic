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
    fun narrowDarkStationCardKeepsOpenAndRemoveSeparate() {
        val stop = BusStop(StopKey(Network("test", "fixture"), "01"), "测试滨海公园东站", 1)
        val actions = mutableListOf<String>()
        compose.setContent {
            val density = Density(LocalDensity.current.density, 1.5f)
            CompositionLocalProvider(LocalDensity provides density) {
                FLightTrafficTheme(darkTheme = true) {
                    Box(Modifier.width(320.dp)) {
                        FavoriteScreen(
                            FavoriteState(stops = listOf(stop)), false,
                            onOpen = { actions += "open" },
                            onRemove = { actions += "remove" },
                            onReload = {},
                        )
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("站点（1）").performClick()
        compose.onNodeWithText(stop.name).performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("取消收藏").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals(listOf("open", "remove"), actions) }
    }

    @Test
    fun darkModeRetryShowsLoadingThenEmpty() {
        val state = mutableStateOf(FavoriteState(failed = true))
        compose.setContent {
            FLightTrafficTheme(darkTheme = true) {
                FavoriteScreen(state.value, false, {}, {}, { state.value = FavoriteState(busy = true) })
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
    fun restorationKeepsSelectedFavoriteTab() {
        fun assertCentered(label: String) {
            val center = compose.onRoot().fetchSemanticsNode().boundsInRoot.center
            val actual = compose.onNodeWithText(label).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.center
            org.junit.Assert.assertEquals(center.x, actual.x, 1f)
            org.junit.Assert.assertEquals(center.y, actual.y, 1f)
        }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            FLightTrafficTheme { FavoriteScreen(FavoriteState(), false, {}, {}, {}) }
        }
        compose.onNodeWithContentDescription("站点（0）").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription("站点（0）").assertIsSelected()
        assertCentered("暂无收藏站点")
        compose.onNodeWithContentDescription("换乘（0）").performClick().assertIsSelected()
        assertCentered("暂无收藏换乘")
        compose.onNodeWithContentDescription("线路（0）").performClick().assertIsSelected()
        assertCentered("暂无收藏线路")
    }
}
