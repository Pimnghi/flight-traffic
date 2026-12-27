package com.flight.traffic

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class TransitPlanTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun click(label: String) = compose.onAllNodesWithText(label)[0].performClick()

    private fun waitFor(matcher: SemanticsMatcher) {
        val nodes = compose.onAllNodes(matcher)
        compose.waitUntil(35000) {
            nodes.fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("规划失败", substring = true).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("未找到可用", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        if (nodes.fetchSemanticsNodes().isEmpty()) {
            error(compose.onAllNodes(hasText("", substring = true)).fetchSemanticsNodes()
                .mapNotNull { it.config.getOrNull(SemanticsProperties.Text) }.toString())
        }
    }

    private fun pick(label: String, keyword: String) {
        click(label)
        compose.onNode(hasSetTextAction()).performTextReplacement(keyword)
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.onNodeWithText("同意并查询").assertDoesNotExist()
        waitFor(hasTestTag("transferChoice"))
        compose.onAllNodesWithTag("transferChoice")[0].performClick()
    }

    private fun report(tag: String): String {
        waitFor(hasTestTag(tag))
        val value = compose.onAllNodesWithTag(tag)[0].fetchSemanticsNode().config[SemanticsProperties.Text]
            .joinToString(" ") { it.text }
        InstrumentationRegistry.getInstrumentation().sendStatus(2, android.os.Bundle().apply { putString(tag, value) })
        return value
    }

    @Test
    fun authorizedConnection() {
        assumeTrue(BuildConfig.HAS_MAP_KEY && InstrumentationRegistry.getArguments().getString("changeProbe") == "yes")
        click("首页")
        click("出行规划")
        pick("选择起点站", "珠海渔女")
        pick("选择终点站", "横琴口岸")
        click("查询出行方案")
        report("planMetrics")
        compose.onNodeWithText("时间为行程估算", substring = true).assertDoesNotExist()
        report("planLeg")
        compose.onNodeWithContentDescription("查看出行方案地图").performClick()
        compose.onNodeWithText("同意并打开").assertDoesNotExist()
        compose.waitUntil(35000) { compose.onAllNodesWithTag("sheetMapReady").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun authorizedTransit() {
        assumeTrue(BuildConfig.HAS_MAP_KEY && InstrumentationRegistry.getArguments().getString("planProbe") == "yes")
        click("首页")
        click("出行规划")
        pick("选择起点站", "香洲")
        pick("选择终点站", "青茂口岸总站")
        click("查询出行方案")
        report("planMetrics")
        compose.onNodeWithText("时间为行程估算", substring = true).assertDoesNotExist()
        report("planLeg")
        compose.onNodeWithContentDescription("查看出行方案地图").performClick()
        compose.onNodeWithText("同意并打开").assertDoesNotExist()
        compose.waitUntil(35000) { compose.onAllNodesWithTag("sheetMapReady").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("收起方案地图").performClick()
        compose.onNodeWithContentDescription("返回出行规划").performClick()
        compose.onAllNodesWithText("香洲", substring = true)[0].performClick()
        waitFor(hasTestTag("nearbyName"))
        compose.onAllNodesWithTag("nearbyName")[0].performClick()
        click("查询出行方案")
        report("planMetrics")
        compose.onNodeWithText("时间为行程估算", substring = true).assertDoesNotExist()
    }
}
