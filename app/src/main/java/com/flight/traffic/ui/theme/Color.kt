package com.flight.traffic.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import com.flight.traffic.R

@Composable
internal fun trafficColors(
    dark: Boolean,
    dynamic: Boolean,
    presetColor: Int? = null,
    pureBlack: Boolean = false,
): ColorScheme {
    val context = LocalContext.current
    val palette = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (dark) darkColorScheme() else lightColorScheme()
    }
    val background = when {
        !dark -> colorResource(R.color.light_background)
        pureBlack -> Color(0xFF010101)
        else -> colorResource(R.color.dark_background)
    }
    val card = if (dark) Color(0xFF1C1C1E) else Color.White
    val scheme = palette.copy(
        background = background,
        surface = card,
        surfaceContainer = card,
        surfaceContainerHighest = card,
        surfaceContainerLowest = background,
    )
    if (dynamic || presetColor == null) return scheme
    return remember(dark, presetColor, background) {
        val seed = Color(presetColor).copy(alpha = 1f)
        val primary = readableAccent(seed, dark)
        val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(seed.toArgb(), it) }
        val companion = Color.hsv((hsv[0] + 60f) % 360f, hsv[1] * 0.55f, if (dark) 0.85f else 0.46f)
        val foreground = if (dark) Color.Black else Color.White
        val container = if (dark) lerp(card, primary, 0.3f) else lerp(card, seed, 0.28f)
        val ink = if (dark) Color.White else Color.Black
        scheme.copy(
            primary = primary,
            onPrimary = foreground,
            primaryContainer = container,
            onPrimaryContainer = ink,
            secondary = lerp(primary, ink, 0.2f),
            onSecondary = foreground,
            secondaryContainer = container,
            onSecondaryContainer = ink,
            tertiary = readableAccent(companion, dark),
            onTertiary = foreground,
            tertiaryContainer = lerp(seed, foreground, 0.55f),
            onTertiaryContainer = ink,
            surfaceTint = primary,
            inversePrimary = readableAccent(seed, !dark),
        )
    }
}

// Keep small accent text legible on both the page and its neutral cards.
internal fun readableAccent(seed: Color, dark: Boolean): Color {
    fun readable(color: Color) = if (dark) color.luminance() >= 0.32f else color.luminance() <= 0.155f
    if (readable(seed)) return seed
    var low = seed
    var high = if (dark) Color.White else Color.Black
    repeat(9) {
        val middle = lerp(low, high, 0.5f)
        if (readable(middle)) high = middle else low = middle
    }
    return high
}
