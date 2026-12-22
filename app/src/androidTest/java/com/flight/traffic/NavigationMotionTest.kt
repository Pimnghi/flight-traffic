package com.flight.traffic

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NavigationMotionTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun swipesChangeFavoriteCategoriesButKeepTopLevelPage() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("设置").fetchSemanticsNodes().isNotEmpty()
        }
        fun swipe(left: Boolean, expected: String) {
            compose.onRoot().performTouchInput { if (left) swipeLeft() else swipeRight() }
            compose.onNode(hasText(expected) and hasClickAction() and androidx.compose.ui.test.isSelected())
                .assertIsSelected()
        }
        swipe(false, "首页")
        swipe(true, "首页")
        compose.onNodeWithText("收藏").performClick()
        swipe(true, "收藏")
        compose.onNode(hasContentDescription("站点（", substring = true)).assertIsSelected()
        swipe(true, "收藏")
        compose.onNode(hasContentDescription("方案（", substring = true)).assertIsSelected()
        swipe(true, "收藏")
        swipe(false, "收藏")
        swipe(false, "收藏")
        compose.onNode(hasContentDescription("线路（", substring = true)).assertIsSelected()
        compose.onNodeWithText("设置").performClick()
        swipe(true, "设置")
        compose.onNodeWithText("外观").performClick()
        compose.onRoot().performTouchInput { swipeRight() }
        compose.onNodeWithText("主题模式").assertIsDisplayed()
        compose.onNodeWithContentDescription("返回").performClick()
        swipe(false, "设置")
    }

    private fun checkSlide(button: String, incoming: String, fromRight: Boolean) {
        val clock = compose.mainClock
        clock.autoAdvance = false
        val page = compose.onNode(hasText(incoming) and !hasClickAction())
        val during = try {
            compose.onNode(hasText(button) or hasContentDescription(button)).performClick()
            clock.advanceTimeBy(PAGE_SLIDE_MS / 2L)
            page.getUnclippedBoundsInRoot().left
        } finally {
            clock.autoAdvance = true
        }
        val end = page.assertIsDisplayed().getUnclippedBoundsInRoot().left
        val delta = during - end
        assertTrue("$button → $incoming: $delta", if (fromRight) delta > 1.dp else delta < (-1).dp)
    }

    @Test
    fun bottomBarSlidesBelowScreenAndReturns() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("设置").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("设置").performClick()
        val bar = compose.onNodeWithText("首页")
        val top = bar.getUnclippedBoundsInRoot().top
        val clock = compose.mainClock
        val privacy = compose.onNodeWithText("隐私政策").performScrollTo()
        try {
            clock.autoAdvance = false
            privacy.performClick()
            clock.advanceTimeBy(PAGE_SLIDE_MS / 2L)
            assertTrue(bar.getUnclippedBoundsInRoot().top > top + 1.dp)
            clock.advanceTimeBy(PAGE_SLIDE_MS * 2L)
            bar.assertDoesNotExist()
            compose.onNodeWithContentDescription("返回").performClick()
            clock.advanceTimeBy(PAGE_SLIDE_MS / 2L)
            assertTrue(bar.getUnclippedBoundsInRoot().top > top + 1.dp)
        } finally {
            clock.autoAdvance = true
        }
        assertTrue(bar.assertIsDisplayed().getUnclippedBoundsInRoot().top == top)
    }

    @Test
    fun tabOrderAndBackStackControlDirection() {
        // Wait for the initial DataStore read before pausing the animation clock.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("收藏").fetchSemanticsNodes().isNotEmpty()
        }
        checkSlide("收藏", "收藏", fromRight = true)
        checkSlide("首页", "首页", fromRight = false)
        checkSlide("设置", "设置", fromRight = true)
        compose.onNodeWithText("隐私政策").performScrollTo()
        checkSlide("隐私政策", "本地存储", fromRight = true)
        checkSlide("返回", "设置", fromRight = false)
    }
}
