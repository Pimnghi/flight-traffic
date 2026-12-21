package com.flight.traffic

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.flight.traffic.feature.detail.DetailPage
import com.flight.traffic.feature.detail.ExpandedMap
import com.flight.traffic.ui.SecondaryLazyColumn
import org.junit.Rule
import org.junit.Test

class ExpandedMapTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun mapEndsAtMidpointEvenWhenHeaderGrows() {
        val header = mutableStateOf(72.dp)
        compose.setContent {
            Box(Modifier.requiredHeight(480.dp)) {
                DetailPage(mapLabel = "地图", header = { Spacer(Modifier.height(header.value)) }) {
                    ExpandedMap { Box(Modifier.fillMaxSize().testTag("map")) }
                    SecondaryLazyColumn(Modifier.testTag("list"), underMap = true) {
                        items(25) { index ->
                            Box(Modifier.fillMaxWidth().height(40.dp).testTag("row$index"))
                        }
                    }
                }
            }
        }
        for (height in listOf(72.dp, 100.dp)) {
            compose.runOnIdle { header.value = height }
            compose.onNodeWithTag("map").assertHeightIsEqualTo(240.dp - height)
            val bottom = compose.onNodeWithTag("map").getUnclippedBoundsInRoot().bottom
            val top = compose.onNodeWithTag("row0").getUnclippedBoundsInRoot().top
            check(kotlin.math.abs((top - bottom).value - 16f) < 1f)
            compose.onNodeWithTag("list").performScrollToIndex(5)
            compose.onNodeWithTag("row5").assertIsDisplayed()
            compose.onNodeWithTag("list").performScrollToIndex(0)
        }
    }
}
