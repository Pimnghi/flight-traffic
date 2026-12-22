package com.flight.traffic

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.flight.traffic.ui.DirectionText
import com.flight.traffic.ui.TransitCard
import com.flight.traffic.ui.theme.FLightTrafficTheme
import org.junit.Rule
import org.junit.Test

class DirectionTextTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun longDirectionWrapsAndKeepsCardClickable() {
        var opened = false
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                FLightTrafficTheme {
                    Column(Modifier.width(320.dp)) {
                        TransitCard("1路", true, "香洲 ↔ 青茂口岸总站") { opened = true }
                    }
                }
            }
        }
        compose.onNodeWithTag("onlineDirection", useUnmergedTree = true)
            .assertTextEquals("香洲 -- 青茂口岸总站")
            .assertContentDescriptionEquals("香洲 双向往返 青茂口岸总站")
            .assertHeightIsAtLeast(40.dp)
        compose.onNodeWithText("香洲 -- 青茂口岸总站").performClick()
        compose.runOnIdle { check(opened) }
    }

    @Test
    fun singleDirectionTransferAndPlainName() {
        compose.setContent {
            FLightTrafficTheme {
                Column(Modifier.width(160.dp)) {
                    DirectionText("甲 → 乙")
                    DirectionText("1路 → 2路 → 3路")
                    DirectionText("香洲")
                }
            }
        }
        compose.onNodeWithText("甲 - 乙").assertContentDescriptionEquals("甲 到 乙")
        compose.onNodeWithText("1路 - 2路 - 3路").assertContentDescriptionEquals("1路 到 2路 到 3路")
        compose.onNodeWithText("香洲").assertIsDisplayed()
    }
}
