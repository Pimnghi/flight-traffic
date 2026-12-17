package com.flight.traffic

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.flight.traffic.feature.navigation.FloatingTabBar
import com.flight.traffic.feature.navigation.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FloatingTabBarTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun crossingTabsPreviewsWithoutNavigatingAndReleaseDoesNotClick() {
        val selected = mutableStateOf(Tab.HOME)
        var clicks = 0
        var ticks = 0
        compose.setContent {
            FloatingTabBar(
                selected.value,
                onClick = { clicks++; selected.value = it },
                onCross = { ticks++ },
                onSnap = { selected.value = it },
            )
        }
        val home = compose.onNodeWithText("首页")
        fun indicatorX() = compose.onNodeWithTag("floatingIndicator", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.center.x
        val initialX = indicatorX()
        home.performTouchInput {
            down(center)
            moveBy(Offset(width * 0.35f, 0f))
            up()
        }
        assertEquals(initialX, indicatorX(), 1f)
        assertEquals(0, ticks)
        home.performTouchInput {
            down(center)
            moveBy(Offset(width * 0.65f, 0f))
        }
        home.assertIsNotSelected()
        compose.onNodeWithText("出行").assertIsNotSelected()
        assertEquals(0, ticks)
        home.performTouchInput { moveBy(Offset(width * 0.4f, 0f)) }
        compose.onNodeWithText("出行").assertIsSelected()
        assertEquals(1, ticks)
        home.performTouchInput { moveBy(Offset(width * 0.05f, 0f)) }
        assertEquals(1, ticks)
        home.performTouchInput { moveBy(Offset(width.toFloat(), 0f)) }
        home.assertIsNotSelected()
        compose.onNodeWithText("收藏").assertIsSelected()
        compose.runOnIdle {
            assertEquals(2, ticks)
            assertEquals(Tab.HOME, selected.value)
        }
        home.performTouchInput {
            moveBy(Offset(-width.toFloat(), 0f))
        }
        compose.onNodeWithText("收藏").assertIsNotSelected()
        compose.onNodeWithText("出行").assertIsSelected()
        assertEquals(3, ticks)
        compose.runOnIdle { assertEquals(Tab.HOME, selected.value) }
        home.performTouchInput { up() }
        compose.runOnIdle { assertEquals(Tab.TRAVEL, selected.value) }
        compose.onNodeWithText("出行").assertIsSelected()
        assertEquals(3, ticks)
        assertEquals(0, clicks)
        val start = indicatorX()
        compose.mainClock.autoAdvance = false
        val middle = try {
            compose.onNodeWithText("设置").performClick()
            compose.mainClock.advanceTimeBy(140)
            indicatorX()
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithText("设置").assertIsSelected()
        assertTrue(middle > start && middle < indicatorX())
        assertEquals(1, clicks)
        assertEquals(3, ticks)
    }
}
