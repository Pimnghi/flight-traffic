package com.flight.traffic

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class NearbyDeviceTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun start() {
        assumeTrue(BuildConfig.WITH_AMAP && BuildConfig.HAS_MAP_KEY)
        compose.onNodeWithText("出行").performClick()
        compose.onNodeWithText("查看附近").performScrollTo().performClick()
        compose.onNodeWithText("定位查站").performClick()
    }

    @Test
    fun cancelBeforePermission() {
        start()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithTag("fixLabel").assertDoesNotExist()
        compose.onNodeWithText("定位查站").assertIsEnabled()
    }

    private fun read(tag: String): String {
        val items = compose.onAllNodesWithTag(tag, useUnmergedTree = true)
        try {
            compose.waitUntil(35000) { items.fetchSemanticsNodes().isNotEmpty() }
        } catch (_: AssertionError) {
            val texts = compose.onAllNodes(hasText("", substring = true)).fetchSemanticsNodes()
                .mapNotNull { it.config.getOrNull(SemanticsProperties.Text) }
            error("Missing $tag: $texts")
        }
        val value = items[0].fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        InstrumentationRegistry.getInstrumentation().sendStatus(2, android.os.Bundle().apply { putString(tag, value) })
        return value
    }

    @Test
    fun authorizedNearbyProbe() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("nearbyProbe") == "yes")
        start()
        compose.onNodeWithText("同意并定位").performClick()
        check(read("fixLabel").contains("模拟位置"))
        val name = read("nearbyName")
        read("nearbyMeters")
        compose.onAllNodesWithTag("nearbyName", useUnmergedTree = true)[0].performTouchInput { click() }
        check(read("nearbyMap") == name)
        compose.onAllNodesWithText("核对站台")[0].performClick()
        compose.onNodeWithText("同意并查询").performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithTag("stationRow").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithTag("stationRow")[0].performClick()
        check(read("stationName") == name)
        read("stationLines")
    }
}
