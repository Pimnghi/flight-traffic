package com.flight.traffic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import com.flight.traffic.feature.detail.DetailPage
import com.flight.traffic.ui.BottomSearchField
import com.flight.traffic.ui.SecondaryLazyColumn
import com.flight.traffic.ui.primaryTitleHeightPx
import com.flight.traffic.ui.TrafficHeader
import com.flight.traffic.ui.glassSurface
import com.flight.traffic.ui.theme.FLightTrafficTheme
import org.junit.Rule
import org.junit.Test

class GlassTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun fieldGradientExtendsBeyondBothRoundedEnds() {
        compose.setContent {
            Column(Modifier.background(Color.Gray)) {
                for (dark in listOf(false, true)) {
                    FLightTrafficTheme(darkTheme = dark) {
                        Box(Modifier.size(240.dp, 40.dp).testTag("field$dark").glassSurface())
                    }
                }
            }
        }
        for (dark in listOf(false, true)) {
            val image = compose.onNodeWithTag("field$dark").captureToImage().toPixelMap()
            val y = image.height / 2
            val center = image[image.width / 2, y].red
            for (x in listOf(image.width / 3, image.width * 2 / 3)) {
                val side = image[x, y].red
                check(if (dark) side > center + 0.01f else side < center - 0.01f)
            }
        }
    }

    @Test
    fun buttonRimDarkensInLightThemeAndBrightensInDarkTheme() {
        compose.setContent {
            Row(Modifier.background(Color.Gray)) {
                for (dark in listOf(false, true)) {
                    FLightTrafficTheme(darkTheme = dark) {
                        Box(Modifier.size(56.dp).testTag("button$dark").glassSurface())
                    }
                }
            }
        }
        for (dark in listOf(false, true)) {
            val image = compose.onNodeWithTag("button$dark").captureToImage().toPixelMap()
            val center = image[image.width / 2, image.height / 2].red
            val edge = image[image.width / 12, image.height / 2].red
            check(if (dark) edge > center + 0.02f else edge < center - 0.02f)
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 31)
    fun bottomFieldSoftensBackgroundWithoutBlockingInput() {
        compose.setContent {
            FLightTrafficTheme(darkTheme = false) {
                DetailPage(
                    mapLabel = "",
                    header = { TrafficHeader("测试", {}) },
                    startAction = {
                        BottomSearchField("", "搜索", Modifier.testTag("glass")) {}
                    },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color.Blue)
                        drawRect(Color.Red, size = Size(size.width / 2, size.height))
                    }
                }
            }
        }
        val field = compose.onNodeWithTag("glass")
        val pixels = field.captureToImage().toPixelMap()
        val y = pixels.height / 4
        val left = pixels[pixels.width / 4, y]
        val right = pixels[pixels.width * 3 / 4, y]
        val middle = pixels[pixels.width / 2, y]
        // The half-opacity white surface adds green to both test bands.
        check(left.green in 0.44f..0.56f && right.green in 0.44f..0.56f)
        check(pixels[pixels.width / 4, pixels.height / 2].green > left.green)
        check(left.red > right.red + 0.15f && right.blue > left.blue + 0.15f)
        check(middle.red > right.red + 0.05f && middle.blue > left.blue + 0.05f)
        field.performClick().assertIsFocused()
    }

    @Test
    @SdkSuppress(minSdkVersion = 31)
    fun brightDividerLeavingTopOfScreenDoesNotFlare() {
        lateinit var scroll: (Int) -> Unit
        compose.setContent {
            FLightTrafficTheme(darkTheme = true) {
                val list = rememberLazyListState()
                val height = primaryTitleHeightPx()
                scroll = { list.requestScrollToItem(1, height + it) }
                Column(Modifier.fillMaxSize().background(Color.Black).testTag("viewport")) {
                    Spacer(Modifier.height(with(androidx.compose.ui.platform.LocalDensity.current) { height.toDp() }))
                    SecondaryLazyColumn(state = list, contentPadding = PaddingValues(0.dp)) {
                        item { Spacer(Modifier.height(80.dp)) }
                        item {
                            Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                                drawRect(Color.White, size = Size(size.width, 2f))
                            }
                        }
                        items(40) { Spacer(Modifier.height(48.dp)) }
                    }
                }
            }
        }
        val samples = (-3..3).map { offset ->
            compose.runOnIdle { scroll(offset) }
            val pixels = compose.onNodeWithTag("viewport").captureToImage().toPixelMap()
            pixels[pixels.width / 2, 2].red
        }
        check(samples.max() - samples.min() < 0.08f) { samples }
    }

    @Test
    fun dividerFadesSmoothlyAcrossHeaderEdge() {
        lateinit var scroll: (Int) -> Unit
        compose.setContent {
            FLightTrafficTheme(darkTheme = false) {
                val list = rememberLazyListState()
                scroll = { list.requestScrollToItem(1, it) }
                Column(Modifier.fillMaxSize().background(Color.White).testTag("viewport")) {
                    Spacer(Modifier.height(with(androidx.compose.ui.platform.LocalDensity.current) {
                        primaryTitleHeightPx().toDp()
                    }).testTag("header"))
                    SecondaryLazyColumn(state = list, contentPadding = PaddingValues(0.dp)) {
                        item { Spacer(Modifier.height(80.dp)) }
                        item {
                            Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                                drawRect(Color.Black, size = Size(size.width, 2f))
                            }
                        }
                        items(40) { Spacer(Modifier.height(48.dp)) }
                    }
                }
            }
        }
        val edge = compose.onNodeWithTag("header").fetchSemanticsNode().size.height
        val depth = with(compose.density) { 6.dp.roundToPx() }
        val samples = (0..depth).map { offset ->
            compose.runOnIdle { scroll(offset) }
            val pixels = compose.onNodeWithTag("viewport").captureToImage().toPixelMap()
            pixels[pixels.width / 2, edge - offset].red
        }
        check(samples.first() < 0.1f && samples.last() > 0.75f) { samples }
        check(samples.zipWithNext().all { (a, b) -> b - a in -0.05f..(2f / depth) }) { samples }
    }

    @Test
    @SdkSuppress(minSdkVersion = 31)
    fun scrollingStrokePastBackButtonDoesNotFlash() {
        lateinit var scroll: (Int) -> Unit
        compose.setContent {
            FLightTrafficTheme(darkTheme = false) {
                val list = rememberLazyListState()
                val overlap = primaryTitleHeightPx() / 2
                scroll = { list.requestScrollToItem(1, overlap + it) }
                Column(Modifier.fillMaxSize()) {
                    TrafficHeader("测试", {}, "返回测试")
                    SecondaryLazyColumn(state = list, contentPadding = PaddingValues(0.dp)) {
                        item { Spacer(Modifier.height(80.dp)) }
                        item {
                            Canvas(Modifier.fillMaxWidth().height(100.dp)) {
                                drawRect(Color.Black, size = Size(size.width, 2f))
                            }
                        }
                        items(40) { Spacer(Modifier.height(48.dp)) }
                    }
                }
            }
        }
        fun sample(offset: Int): Float {
            compose.runOnIdle { scroll(offset) }
            val image = compose.onNodeWithContentDescription("返回测试").captureToImage().toPixelMap()
            return image[image.width * 3 / 4, image.height / 2 + 1].red
        }
        check(kotlin.math.abs(sample(0) - sample(3)) < 0.05f)
    }

    @Test
    @SdkSuppress(minSdkVersion = 31)
    fun thinStrokeLeavingViewportDoesNotFlash() {
        val offset = mutableIntStateOf(0)
        compose.setContent {
            FLightTrafficTheme(darkTheme = false) {
                DetailPage(
                    mapLabel = "",
                    header = { TrafficHeader("测试", {}) },
                    startAction = { BottomSearchField("", "搜索", Modifier.testTag("glass")) {} },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color.White)
                        drawRect(Color.Black, Offset(0f, size.height - 2f - offset.intValue), Size(size.width, 2f))
                    }
                }
            }
        }
        fun sample(): Float {
            val image = compose.onNodeWithTag("glass").captureToImage().toPixelMap()
            return image[image.width / 2, image.height * 3 / 4].red
        }
        val edge = sample()
        compose.runOnIdle { offset.intValue = 3 }
        check(kotlin.math.abs(edge - sample()) < 0.05f)
    }
}
