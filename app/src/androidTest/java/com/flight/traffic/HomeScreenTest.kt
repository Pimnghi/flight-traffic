package com.flight.traffic

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.flight.traffic.feature.navigation.TrafficNavHost
import com.flight.traffic.ui.theme.FLightTrafficTheme
import androidx.activity.compose.setContent
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun darkThemeShowsHomeAndNavigation() {
        compose.runOnUiThread {
            compose.activity.setContent {
                FLightTrafficTheme(darkTheme = true) { TrafficNavHost() }
            }
        }
        compose.onNodeWithText("珠海市").assertIsDisplayed()
        compose.onNodeWithText("首页").assertIsSelected()
        compose.onNodeWithText("查线路").assertIsSelected()
    }

    @Test
    fun navigationPreservesHomeInputAndBackReturnsHome() {
        compose.onNodeWithText("查站点").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("测试站")
        compose.onNodeWithText("换乘").performClick()
        compose.onNodeWithText("公交换乘规划暂未开放").assertIsDisplayed()
        compose.onNodeWithText("收藏").performClick()
        compose.onNodeWithText("线路与站点收藏页面暂未开放").assertIsDisplayed()
        compose.onNodeWithText("设置").performClick()
        compose.onNodeWithText("主题跟随系统，暂不支持手动切换").assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("首页").assertIsSelected()
        compose.onNodeWithText("查站点").assertIsSelected()
        compose.onNodeWithText("测试站").assertIsDisplayed()
    }

    @Test
    fun switchToStopsAndReturnFromSearchNotice() {
        compose.onNodeWithText("珠海市").assertIsDisplayed()
        compose.onNodeWithText("查询").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("123")
        compose.onNodeWithText("查站点").performClick()
        compose.onNodeWithText("查询").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("测试站")
        compose.onNodeWithText("查询").performClick()
        compose.onNodeWithText("公交查询暂未开放").assertIsDisplayed()
        compose.onNodeWithText("返回首页").performClick()
        compose.onNodeWithText("测试站").assertIsDisplayed()
    }
}
