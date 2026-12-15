package com.flight.traffic

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.flight.traffic.feature.favorite.FavoriteScreen
import com.flight.traffic.feature.favorite.FavoriteState
import com.flight.traffic.ui.theme.FLightTrafficTheme
import org.junit.Rule
import org.junit.Test

class StatusScreenTest {
    @get:Rule
    val compose = createComposeRule()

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
        compose.onNodeWithText("站点（0）").performClick()
        compose.onNodeWithText("暂无收藏站点").assertIsDisplayed()
    }

    @Test
    fun restorationKeepsSelectedFavoriteTab() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            FLightTrafficTheme { FavoriteScreen(FavoriteState(), false, {}, {}, {}) }
        }
        compose.onNodeWithText("站点（0）").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("站点（0）").assertIsSelected()
        compose.onNodeWithText("暂无收藏站点").assertIsDisplayed()
    }
}
