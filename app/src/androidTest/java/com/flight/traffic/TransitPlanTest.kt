package com.flight.traffic

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.data.local.datastore.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
        click("搜索珠海站点")
        if (compose.onAllNodesWithText("同意并查询").fetchSemanticsNodes().isNotEmpty()) click("同意并查询")
        waitFor(hasTestTag("transferChoice"))
        compose.onAllNodesWithTag("transferChoice")[0].performClick()
    }

    private fun report(tag: String): String {
        waitFor(hasTestTag(tag))
        val value = compose.onAllNodesWithTag(tag)[0].fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        InstrumentationRegistry.getInstrumentation().sendStatus(2, android.os.Bundle().apply { putString(tag, value) })
        return value
    }

    @Test
    fun transferCardOpensPickerBeforeConsent() {
        assumeTrue(BuildConfig.HAS_MAP_KEY)
        assumeTrue(!runBlocking { SettingsRepository(compose.activity).settings.first().transferConsent })
        waitFor(hasText("出行"))
        click("出行")
        compose.onNodeWithText("选择起点站").assertIsDisplayed().performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("测试站")
        compose.onNodeWithText("搜索珠海站点").performClick()
        compose.onNodeWithText("同意并查询").assertIsDisplayed()
        compose.onNodeWithText("高德地图开放平台隐私权政策").assertIsDisplayed()
        compose.onAllNodesWithText("取消").onLast().performClick()
        compose.onNodeWithText("同意并查询").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).assertTextContains("测试站")
    }

    @Test
    fun authorizedConnection() {
        assumeTrue(BuildConfig.HAS_MAP_KEY && InstrumentationRegistry.getArguments().getString("changeProbe") == "yes")
        click("出行")
        pick("选择起点站", "珠海渔女")
        pick("选择终点站", "横琴口岸")
        click("查询换乘方案")
        report("planCount")
        report("planMetrics")
        report("planLeg")
        compose.onAllNodesWithText("查看换乘地图")[0].performScrollTo().performClick()
        click("同意并打开")
        report("transferMap")
    }

    @Test
    fun authorizedTransit() {
        assumeTrue(BuildConfig.HAS_MAP_KEY && InstrumentationRegistry.getArguments().getString("planProbe") == "yes")
        click("出行")
        pick("选择起点站", "香洲")
        pick("选择终点站", "青茂口岸总站")
        click("查询换乘方案")
        report("planMetrics")
        report("planLeg")
        compose.onAllNodesWithText("查看换乘地图")[0].performScrollTo().performClick()
        click("同意并打开")
        report("transferMap")
        compose.onNodeWithContentDescription("返回方案").performClick()
        compose.onNodeWithText("使用当前位置").performScrollTo().performClick()
        click("同意并定位")
        waitFor(hasText("当前位置（模拟位置）"))
        click("查询换乘方案")
        report("planMetrics")
    }
}
