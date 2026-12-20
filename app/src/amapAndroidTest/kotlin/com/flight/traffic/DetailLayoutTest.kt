package com.flight.traffic

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.flight.traffic.feature.detail.DetailFavorite
import com.flight.traffic.feature.detail.DetailPage
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.flight.traffic.feature.detail.StopNodeRow
import com.flight.traffic.feature.navigation.SlidingPageDialog
import com.flight.traffic.ui.TrafficHeader
import org.junit.Rule
import org.junit.Test

class DetailLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun routeControlsAndNumberedStops() {
        val map = mutableStateOf(false)
        val saved = mutableStateOf(false)
        val reverse = mutableStateOf(false)
        compose.setContent {
            SlidingPageDialog({}) { close ->
                Surface(Modifier.fillMaxSize(), color = Color.White) {
                    Box(Modifier.safeDrawingPadding().fillMaxSize().testTag("safePage")) {
                        DetailPage(
                            onSwitch = { reverse.value = !reverse.value },
                            mapLabel = "查看线路地图",
                            mapVisible = map.value,
                            onMap = { map.value = !map.value },
                            header = {
                                TrafficHeader("线路详情", close) {
                                    DetailFavorite(saved.value, true, { saved.value = !saved.value })
                                }
                            },
                        ) {
                            val stops = listOf("示例广场", "中心站", "示例公园")
                            (if (reverse.value) stops.reversed() else stops).forEachIndexed { index, name ->
                                StopNodeRow(index, stops.lastIndex) { Text(name) }
                            }
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("收藏").performClick()
        compose.onNodeWithContentDescription("取消收藏").assertIsOn()
        val page = compose.onNodeWithTag("safePage").getUnclippedBoundsInRoot()
        val switch = compose.onNodeWithContentDescription("切换方向")
        val show = compose.onNodeWithContentDescription("查看线路地图")
        val back = compose.onNodeWithContentDescription("返回").getUnclippedBoundsInRoot()
        for (button in listOf(switch, show)) {
            button.assertWidthIsEqualTo(40.dp).assertHeightIsEqualTo(40.dp)
            val bounds = button.getUnclippedBoundsInRoot()
            val topOffset = (back.top + back.bottom) / 2 - page.top
            val bottomOffset = page.bottom - (bounds.top + bounds.bottom) / 2
            org.junit.Assert.assertEquals(topOffset.value, bottomOffset.value, 0.5f)
        }
        org.junit.Assert.assertTrue(switch.getUnclippedBoundsInRoot().right < show.getUnclippedBoundsInRoot().left)
        switch.performClick()
        compose.onNodeWithText("1").assertIsDisplayed()
        compose.onNodeWithContentDescription("查看线路地图").performClick()
        compose.onNodeWithContentDescription("收起地图").assertIsDisplayed()
        val first = compose.onNodeWithText("示例公园").getUnclippedBoundsInRoot()
        val last = compose.onNodeWithText("示例广场").getUnclippedBoundsInRoot()
        org.junit.Assert.assertTrue(first.bottom <= last.top)
        compose.onNodeWithText("3").assertIsDisplayed()
    }
}
