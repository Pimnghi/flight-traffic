package com.flight.traffic

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.unit.dp
import com.flight.traffic.feature.settings.ColorSelector
import com.flight.traffic.domain.model.AppSettings
import com.flight.traffic.ui.theme.readableAccent
import org.junit.Assert.assertTrue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import com.flight.traffic.ui.theme.FLightTrafficTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test

class ThemeColorTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun systemAndPresetColorsShareOneSelection() {
        val settings = mutableStateOf(AppSettings())
        compose.setContent {
            val current = settings.value
            FLightTrafficTheme(dynamicColor = current.dynamicColor, presetColor = current.presetColor) {
                Column {
                    ColorSelector(current) { color ->
                        settings.value = current.copy(
                            dynamicColor = color == null,
                            presetColor = color ?: current.presetColor,
                        )
                    }
                }
            }
        }
        val system = compose.onNodeWithContentDescription(if (Build.VERSION.SDK_INT >= 31) "动态取色" else "默认配色")
        val pink = compose.onNodeWithContentDescription("粉红色")
        compose.onNodeWithText("粉红色").assertDoesNotExist()
        compose.onNodeWithText("Material 3 调色板").assertDoesNotExist()
        compose.onNodeWithText("自定义").assertDoesNotExist()
        system.assertIsSelected().assertWidthIsEqualTo(32.dp).assertHeightIsEqualTo(32.dp)
        pink.assertWidthIsEqualTo(32.dp).assertHeightIsEqualTo(32.dp)
        compose.onNodeWithContentDescription("蓝色").assertIsNotSelected()
        pink.assertIsNotSelected().performClick()
        pink.assertIsSelected()
        system.assertIsNotSelected().performClick()
        system.assertIsSelected()
        pink.assertIsNotSelected()
        compose.runOnIdle { assertEquals(0xFFC94373.toInt(), settings.value.presetColor) }
    }

    @Test
    fun sevenColumnsKeepLastRowAligned() {
        compose.setContent {
            FLightTrafficTheme {
                Column(Modifier.width(320.dp)) { ColorSelector(AppSettings()) {} }
            }
        }
        fun center(name: String) = compose.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot.center
        assertEquals(center("松绿").y, center("黄色").y, 1f)
        assertTrue(center("酸橙色").y > center("黄色").y)
        assertEquals(center("琥珀色").x, center("灰色").x, 1f)
    }

    @Test
    fun extremeSeedsStayReadableOnFilledCards() {
        for (seed in listOf(Color.White, Color.Black, Color.Yellow, Color.Blue, Color.Red, Color.Green)) {
            val light = readableAccent(seed, false).luminance()
            val dark = readableAccent(seed, true).luminance()
            assertTrue((Color(0xFFF2F1F7).luminance() + .05f) / (light + .05f) >= 4.5f)
            assertTrue((dark + .05f) / (Color(0xFF1C1C1E).luminance() + .05f) >= 4.5f)
        }
    }

    @Test
    fun pageAndCardStayFixedAcrossAccentModes() {
        compose.setContent {
            val context = LocalContext.current
            for (dark in listOf(false, true)) {
                val background = if (dark) Color(0xFF121212) else Color(0xFFF2F1F7)
                val card = if (dark) Color(0xFF1C1C1E) else Color.White
                for (dynamic in listOf(false, true)) {
                    FLightTrafficTheme(dark, dynamic, AppSettings.DEFAULT_PRESET, pureBlack = true) {
                        val colors = MaterialTheme.colorScheme
                        assertEquals(if (dark) Color(0xFF010101) else background, colors.background)
                        assertEquals(colors.background, colors.surfaceContainerLowest)
                        assertEquals(card, colors.surface)
                    }
                    val expected = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                    } else {
                        if (dark) darkColorScheme() else lightColorScheme()
                    }
                    FLightTrafficTheme(darkTheme = dark, dynamicColor = dynamic, presetColor = 0xFF1976D2.toInt()) {
                        assertEquals(background, MaterialTheme.colorScheme.background)
                        assertEquals(card, MaterialTheme.colorScheme.surfaceContainerHighest)
                    }
                    FLightTrafficTheme(darkTheme = dark, dynamicColor = dynamic) {
                        val colors = MaterialTheme.colorScheme
                        assertEquals(expected.primary, colors.primary)
                        assertEquals(background, colors.background)
                        assertEquals(card, colors.surface)
                        assertEquals(card, colors.surfaceContainer)
                        assertEquals(card, colors.surfaceContainerHighest)
                        assertNotEquals(colors.background, colors.surfaceContainerHighest)
                    }
                }
            }
        }
    }
}
