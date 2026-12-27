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
        compose.waitUntil(10000) { compose.onAllNodesWithText("附近站点").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("附近站点").performScrollTo().performClick()
    }

    @Test
    fun directEntryBeforePermission() {
        assumeTrue(compose.activity.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED)
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        start()
        compose.waitUntil(10000) {
            automation.rootInActiveWindow?.packageName?.toString()?.endsWith("permissioncontroller") == true
        }
        automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        compose.waitUntil(10000) {
            compose.onAllNodesWithContentDescription("重新定位").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("附近站点").assertIsDisplayed()
        compose.onNodeWithText("允许高德使用位置查站").assertDoesNotExist()
        compose.onNodeWithText("同意并查询附近站点").assertDoesNotExist()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("附近站点").assertIsEnabled()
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
        val name = read("nearbyName")
        read("nearbyMeters")
        compose.onNodeWithContentDescription("重新定位").assertIsEnabled()
        compose.onNodeWithContentDescription("附近地图").assertIsEnabled()
        compose.onNodeWithTag("fixLabel").assertDoesNotExist()
        compose.onAllNodesWithTag("nearbyName", useUnmergedTree = true)[0].performTouchInput { click() }
        compose.waitUntil(35000) { compose.onAllNodesWithTag("sheetMapReady").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithTag("nearbyMeters", useUnmergedTree = true)[0].performTouchInput { click() }
        compose.onNodeWithText("同意并查询").assertDoesNotExist()
        compose.waitUntil(30000) { compose.onAllNodesWithTag("stationRow").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithTag("stationRow")[0].performClick()
        check(read("stationName") == name)
        compose.onNodeWithTag("stationList").performScrollToNode(hasTestTag("stationLines"))
        read("stationLines")
    }
}
