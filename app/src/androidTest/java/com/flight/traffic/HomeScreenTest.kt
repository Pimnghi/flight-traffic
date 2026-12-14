package com.flight.traffic

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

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
