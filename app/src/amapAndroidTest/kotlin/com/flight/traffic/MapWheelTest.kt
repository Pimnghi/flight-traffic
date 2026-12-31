package com.flight.traffic

import android.graphics.Point
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.flight.traffic.feature.home.mapWheelZoom
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MapWheelTest {
    @get:Rule val compose = createComposeRule()

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun wheelZoomsAtPointerWithoutTakingTouchInput() {
        val calls = mutableListOf<Pair<Float, Point>>()
        val touches = mutableListOf<Int>()
        compose.setContent {
            Box(Modifier.size(160.dp).testTag("map").mapWheelZoom { delta, point ->
                calls.add(delta to point)
            }) {
                AndroidView(
                    factory = { context ->
                        View(context).apply {
                            setOnGenericMotionListener { _, event -> event.actionMasked == MotionEvent.ACTION_SCROLL }
                            setOnTouchListener { _, event ->
                                touches.add(event.actionMasked)
                                true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        val map = compose.onNodeWithTag("map")
        map.performTouchInput { click() }
        map.performMouseInput {
            moveTo(Offset(40f, 60f))
            scroll(-1f)
            scroll(1f)
            exit()
        }
        map.performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(listOf(0.5f to Point(40, 60), -0.5f to Point(40, 60)), calls)
            assertEquals(List(2) { listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP) }.flatten(), touches)
        }
    }
}
