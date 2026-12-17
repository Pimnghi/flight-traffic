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

    private fun openConsent() {
        assumeTrue(BuildConfig.WITH_AMAP && BuildConfig.HAS_MAP_KEY)
        compose.onNodeWithText("出行").performClick()
        compose.onNodeWithText("搜索").performClick()
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("1路")
        compose.onNodeWithText("查询").performScrollTo().performClick()
        compose.onNodeWithText("同意并查询").assertIsDisplayed()
    }

    @Test
    fun cancelKeepsLocalSearchAvailable() {
        openConsent()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("珠海市 · 高德线路").assertDoesNotExist()
        compose.onNodeWithText("查询").assertIsEnabled()
    }

    @Test
    fun authorizedZhuhaiProbe() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("consentZhuhaiLineProbe") == "yes")
        openConsent()
        compose.onNodeWithText("同意并查询").performClick()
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
        openConsent()
        compose.onNodeWithText("同意并查询").performClick()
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
        val direction = read("detailDirection")
        read("stopCount")
        compose.onNodeWithText("查看线路地图").performClick()
        compose.onNodeWithText("同意并打开").performClick()
        check(read("routeMapLoaded") == direction)
        compose.onNodeWithTag("stop-0").performScrollTo().performClick()
        compose.onNodeWithTag("stop-0").assertIsSelected()
        compose.onNodeWithText("切换方向").performClick()
        compose.waitUntil(35000) {
            compose.onAllNodesWithTag("detailDirection").fetchSemanticsNodes()
                .any { it.config[SemanticsProperties.Text].first().text != direction }
        }
        check(read("detailDirection") == direction.split(" → ").reversed().joinToString(" → "))
        read("stopCount")
        check(read("routeMapLoaded") == direction.split(" → ").reversed().joinToString(" → "))
    }
}
