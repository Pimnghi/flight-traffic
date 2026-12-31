package com.flight.traffic

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test

class SettingsNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun open(label: String) {
        // The travel card and the bottom bar share a label.
        compose.onNode(hasText(label) and hasAnyAncestor(hasScrollAction()))
            .performScrollTo().performClick()
    }

    private fun back() {
        compose.onNodeWithContentDescription("返回").performClick()
    }

    @Test
    fun fiveCardsOpenSeparateSettings() {
        compose.waitUntil(10_000) { compose.onAllNodesWithText("设置").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("设置").performClick()
        compose.onNodeWithText("珠海市").assertIsDisplayed()
        compose.onNodeWithText("公交数据缓存").assertDoesNotExist()
        compose.onNodeWithText("关于").assertExists()
        compose.onNodeWithText("主题模式").assertDoesNotExist()
        compose.onNodeWithText("搜索页显示最近搜索").assertDoesNotExist()
        compose.onNodeWithText("地图显示公交站点").assertDoesNotExist()
        compose.onNodeWithText("清理过期缓存").assertDoesNotExist()

        val titleY = compose.onNode(hasText("设置") and !hasClickAction()).fetchSemanticsNode().boundsInRoot.center.y
        val cardTop = compose.onNodeWithText("默认城市").assertHeightIsEqualTo(48.dp)
            .fetchSemanticsNode().boundsInRoot.top
        open("默认城市")
        compose.onNodeWithText("当前城市").assertIsDisplayed()
        "IOUV".forEach { compose.onNodeWithText(it.toString()).assertDoesNotExist() }
        compose.onNodeWithText("当前仅支持珠海市").assertIsDisplayed()
        compose.onNodeWithText("阿坝藏族羌族自治州").assertIsNotEnabled().assertHasNoClickAction()
        compose.onNode(hasText("Z") and hasClickAction()).assertDoesNotExist()
        val search = compose.onNode(hasSetTextAction())
        search.assertHeightIsEqualTo(44.dp)
        search.performTextInput("不存在的城市")
        compose.onNodeWithText("未找到匹配的城市").assertIsDisplayed()
        search.performTextReplacement("北京")
        compose.onNodeWithText("北京市").assertIsNotEnabled()
        search.performTextReplacement("珠海")
        search.performImeAction()
        compose.onNodeWithText("珠海市").performScrollTo().assertIsSelected()
        compose.onNodeWithText("珠海市").assertIsSelected().performClick()
        compose.onNodeWithText("当前城市").assertIsDisplayed()
        compose.onNodeWithText("阿坝藏族羌族自治州").assertIsDisplayed()
        search.assertIsNotFocused()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("珠海市") and hasClickAction())
        compose.mainClock.autoAdvance = false
        try {
            compose.onNode(hasText("珠海市") and hasClickAction())
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.mainClock.advanceTimeBy(96)
            fun scrollPosition() = compose.onNode(hasScrollToIndexAction()).fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value()
            val during = scrollPosition()
            compose.mainClock.advanceTimeBy(96)
            val later = scrollPosition()
            check(during > later) { "回顶位置 $during -> $later" }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithText("当前城市").assertIsDisplayed()
        back()
        open("外观")
        val mode = compose.onNodeWithText("主题模式")
        org.junit.Assert.assertEquals(titleY, compose.onNodeWithText("外观").fetchSemanticsNode().boundsInRoot.center.y, 1f)
        org.junit.Assert.assertEquals(titleY, compose.onNodeWithContentDescription("返回").fetchSemanticsNode().boundsInRoot.center.y, 1f)
        org.junit.Assert.assertEquals(cardTop, mode.fetchSemanticsNode().boundsInRoot.top, 1f)
        mode.assertIsDisplayed().performClick()
        compose.onNodeWithText("主题样式").assertIsDisplayed()
        compose.onNodeWithText("跟随系统").assertIsSelected()
        compose.onNode(hasText("浅色") and hasClickAction()).assertIsDisplayed()
        fun selectTheme(label: String) {
            compose.onNode(hasText(label) and hasClickAction()).performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasText(label) and isSelected()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("主题样式").assertIsDisplayed()
        }
        selectTheme("浅色")
        selectTheme("深色")
        back()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("主题模式") and hasText("深色")).fetchSemanticsNodes().isNotEmpty()
        }
        val black = compose.onNodeWithText("纯黑背景")
        black.assertIsOff().performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("纯黑背景") and isOn()).fetchSemanticsNodes().isNotEmpty() }
        mode.performClick()
        selectTheme("浅色")
        back()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("主题模式") and hasText("浅色")).fetchSemanticsNodes().isNotEmpty()
        }
        black.assertIsDisplayed().assertIsOn().assertIsEnabled()
        mode.performClick()
        selectTheme("深色")
        back()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("纯黑背景") and isOn()).fetchSemanticsNodes().isNotEmpty() }
        black.performClick()
        mode.performClick()
        selectTheme("跟随系统")
        back()
        compose.onNodeWithText("主题色").assertIsDisplayed()
        val floating = compose.onNodeWithText("使用悬浮导航栏")
        floating.performScrollTo().assertIsOff().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("使用悬浮导航栏") and isOn()).fetchSemanticsNodes().isNotEmpty()
        }
        back()
        compose.onNode(hasText("首页") and hasClickAction()).performClick()
        compose.onNodeWithText("设置").performClick()
        open("外观")
        floating.performScrollTo().assertIsOn().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("使用悬浮导航栏") and isOff()).fetchSemanticsNodes().isNotEmpty()
        }
        back()

        open("搜索")
        compose.onNodeWithText("地图显示公交站点").assertDoesNotExist()
        compose.onNodeWithText("搜索页显示最近搜索").assertIsDisplayed().assertHeightIsEqualTo(48.dp)
        back()
        open("地图")
        compose.onNodeWithText("搜索页显示最近搜索").assertDoesNotExist()
        compose.onNodeWithText("地图显示公交站点").assertIsDisplayed()
        compose.onNodeWithText("地图样式").performClick()
        compose.onNodeWithText("卫星地图").performClick().assertIsSelected()
        back()
        compose.onNodeWithText("卫星地图").assertIsDisplayed()
        compose.onNodeWithText("地图样式").performClick()
        compose.onNodeWithText("公交地图").performClick().assertIsSelected()
        back()
        back()
        open("数据")
        val cache = if (BuildConfig.DEMO) R.string.settings_demo_cache else R.string.settings_cache
        compose.onNodeWithText(compose.activity.getString(cache)).assertIsDisplayed()
        back()
        compose.onNode(hasText("设置") and hasClickAction()).assertIsSelected()
    }
}
