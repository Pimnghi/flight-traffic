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
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("1路")
        compose.onNodeWithText("高德在线查线路").performScrollTo().performClick()
        compose.onNodeWithText("同意并查询").assertIsDisplayed()
    }

    @Test
    fun cancelKeepsLocalSearchAvailable() {
        openConsent()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("珠海市 · 高德线路").assertDoesNotExist()
        compose.onNodeWithText("高德在线查线路").assertIsEnabled()
    }

    @Test
    fun authorizedZhuhaiProbe() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("consentZhuhaiLineProbe") == "yes")
        openConsent()
        compose.onNodeWithText("同意并查询").performClick()
        val directions = compose.onAllNodesWithTag("onlineDirection")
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
}
