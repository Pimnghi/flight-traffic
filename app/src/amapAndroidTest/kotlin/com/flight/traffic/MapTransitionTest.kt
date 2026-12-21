package com.flight.traffic

import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.flight.traffic.feature.home.mapPageEntered
import org.junit.Rule
import org.junit.Test

class MapTransitionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun waitsUntilSlideFinishesBeforeAttachingMap() {
        lateinit var nav: NavHostController
        compose.setContent {
            nav = rememberNavController()
            NavHost(nav, startDestination = "plans") {
                composable("plans") { Text("方案") }
                composable("map", enterTransition = { slideInHorizontally(tween(400)) { it } }) {
                    Text(if (mapPageEntered()) "创建地图" else "等待转场")
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { nav.navigate("map") }
        compose.mainClock.advanceTimeBy(160)
        compose.onNodeWithText("等待转场").assertExists()
        compose.onNodeWithText("创建地图").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("创建地图").assertIsDisplayed()
    }
}
