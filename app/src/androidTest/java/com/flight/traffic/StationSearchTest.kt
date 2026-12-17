package com.flight.traffic

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class StationSearchTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun consent() {
        assumeTrue(BuildConfig.WITH_AMAP && BuildConfig.HAS_MAP_KEY)
        compose.onNodeWithText("出行").performClick()
        compose.onNodeWithText("搜索").performClick()
        compose.onNodeWithText("查站点").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("香洲")
        compose.onNodeWithText("查询").performScrollTo().performClick()
    }

    @Test
    fun cancelWithoutQuery() {
        consent()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("查询").assertIsEnabled()
    }

    private fun waitFor(tag: String): SemanticsNodeInteraction {
        val nodes = compose.onAllNodesWithTag(tag)
        compose.waitUntil(30000) {
            nodes.fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithTag("lineFailure").fetchSemanticsNodes().isNotEmpty()
        }
        return nodes[0]
    }

    private fun report(tag: String): String {
        val text = waitFor(tag).fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        InstrumentationRegistry.getInstrumentation().sendStatus(2, android.os.Bundle().apply { putString(tag, text) })
        return text
    }

    @Test
    fun authorizedStationProbe() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("stationProbe") == "yes")
        consent()
        compose.onNodeWithText("同意并查询").performClick()
        waitFor("stationRow").performClick()
        val name = report("stationName")
        check(name.contains("香洲"))
        report("stationLocation")
        report("stationLines")
        compose.onNodeWithText("查看站点地图").performClick()
        compose.onNodeWithText("同意并打开").performClick()
        check(report("stationMapReady") == name)
        compose.onNodeWithText("收起地图").performClick()
        waitFor("stationLine").performScrollTo().performClick()
        report("detailName")
        report("stopCount")
        waitFor("openStop-0").performScrollTo().performClick()
        report("stationName")
        compose.onNodeWithContentDescription("返回").performClick()
        report("detailName")
        compose.onNodeWithContentDescription("返回站点").performClick()
        check(report("stationName") == name)
    }
}
