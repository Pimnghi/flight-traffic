package com.flight.traffic

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class LineSearchTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun submitSearch() {
        assumeTrue(BuildConfig.WITH_AMAP && BuildConfig.HAS_MAP_KEY)
        compose.onNodeWithText("搜索").performClick()
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("1路")
        compose.onNode(hasSetTextAction()).performImeAction()
    }

    @Test
    fun authorizedZhuhaiProbe() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("consentZhuhaiLineProbe") == "yes")
        submitSearch()
        compose.onNodeWithText("同意并查询").assertDoesNotExist()
        val directions = compose.onAllNodesWithTag("onlineDirection", useUnmergedTree = true)
        val errors = compose.onAllNodesWithTag("lineFailure")
        compose.waitUntil(45000) {
            directions.fetchSemanticsNodes().isNotEmpty() || errors.fetchSemanticsNodes().isNotEmpty()
        }
        val rows = directions.fetchSemanticsNodes()
        val visible = rows.ifEmpty { errors.fetchSemanticsNodes() }.map { it.config[SemanticsProperties.Text] }
        InstrumentationRegistry.getInstrumentation().sendStatus(2, android.os.Bundle().apply {
            putString("visibleResult", visible.toString())
        })
        check(rows.isNotEmpty()) { visible.toString() }
    }

    @Test
    fun authorizedLineDetails() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("consentLineDetails") == "yes")
        submitSearch()
        compose.onNodeWithText("同意并查询").assertDoesNotExist()
        val results = compose.onAllNodesWithTag("onlineDirection", useUnmergedTree = true)
        compose.waitUntil(35000) { results.fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithTag("onlineRow")[0].performClick()
        fun read(tag: String): String {
            compose.waitUntil(35000) {
                compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() ||
                    compose.onAllNodesWithText("重试").fetchSemanticsNodes().isNotEmpty()
            }
            val value = compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.Text].first().text
            InstrumentationRegistry.getInstrumentation().sendStatus(2, android.os.Bundle().apply {
                putString(tag, value)
            })
            return value
        }
        check(read("detailName").startsWith("1路"))
        fun direction(): String {
            val values = compose.onNodeWithTag("detailDirection").fetchSemanticsNode().config[SemanticsProperties.Text]
            return values.single().text.replace(" -- ", " - ")
        }
        fun checkStopCount() {
            compose.onNodeWithTag("routeList").performScrollToNode(hasTestTag("stopCount"))
            read("stopCount")
            compose.onNodeWithTag("routeList").performScrollToIndex(0)
        }
        val before = direction()
        checkStopCount()
        compose.onNodeWithContentDescription("查看线路地图").performClick()
        compose.onNodeWithText("同意并打开").assertDoesNotExist()
        compose.onNodeWithContentDescription("收起地图").assertIsDisplayed()
        compose.waitUntil(35000) { compose.onAllNodesWithTag("sheetMapReady").fetchSemanticsNodes().isNotEmpty() }
        val sheet = compose.onNodeWithTag("mapSheet").getUnclippedBoundsInRoot()
        compose.onNodeWithContentDescription("收起地图").performTouchInput {
            swipe(center, center.copy(y = (sheet.bottom - sheet.top).toPx() / 2))
        }
        compose.onNodeWithTag("routeList").performScrollToNode(hasTestTag("stop-0"))
        compose.onNodeWithTag("stop-0").performClick()
        compose.onNodeWithTag("stop-0").assertIsSelected()
        compose.onNodeWithContentDescription("收起地图").performClick()
        compose.onNodeWithContentDescription("切换方向").performClick()
        compose.waitUntil(35000) {
            compose.onAllNodesWithTag("detailDirection").fetchSemanticsNodes()
                .isNotEmpty() && direction() != before
        }
        check(direction() == before.split(" - ").reversed().joinToString(" - "))
        checkStopCount()
        compose.onNodeWithContentDescription("查看线路地图").performClick()
        compose.waitUntil(35000) { compose.onAllNodesWithTag("sheetMapReady").fetchSemanticsNodes().isNotEmpty() }
    }
}
