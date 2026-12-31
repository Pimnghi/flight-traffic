package com.flight.traffic.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.unit.dp

internal val GlassBlurRadius = 16.dp

@Composable
internal fun Modifier.glassBackdrop(): Modifier {
    val controls = LocalGlassBounds.current ?: return this
    if (android.os.Build.VERSION.SDK_INT < 31) return this
    val origin = remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { origin.value = it.positionInRoot() }.drawWithCache {
        val mask = glassMask(controls.values, Rect(origin.value, size))
            ?: return@drawWithCache onDrawWithContent { drawContent() }
        val source = obtainGraphicsLayer()
        val radius = GlassBlurRadius.toPx()
        val blurred = obtainGraphicsLayer().apply {
            renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
        }
        onDrawWithContent {
            source.record { this@onDrawWithContent.drawContent() }
            drawLayer(source)
            blurred.record { drawLayer(source) }
            clipPath(mask) { drawLayer(blurred) }
        }
    }
}

internal val LocalGlassBounds = staticCompositionLocalOf<MutableMap<Any, Rect>?> { null }

@Composable
internal fun GlassHost(content: @Composable () -> Unit) {
    val bounds = remember { mutableStateMapOf<Any, Rect>() }
    CompositionLocalProvider(LocalGlassBounds provides bounds, content = content)
}

@Composable
internal fun Modifier.glassSurface(nonLinear: Boolean = false, tint: Color = Color.Transparent): Modifier {
    val bounds = LocalGlassBounds.current
    val surface = MaterialTheme.colorScheme.surface
    val rim = if (surface.luminance() < 0.5f) Color(0xFFF2F1F6) else Color(0xFF1C1C1E)
    val token = remember { Any() }
    DisposableEffect(bounds) { onDispose { bounds?.remove(token) } }
    val tracked = onGloballyPositioned { coordinates ->
        val rect = Rect(coordinates.positionInRoot(), coordinates.size.toSize())
        bounds?.set(token, rect)
    }
    return tracked.drawWithCache {
        val rect = Rect(Offset.Zero, size)
        if (rect.isEmpty) return@drawWithCache onDrawBehind {}
        val radiusX = rect.width / 2
        val radiusY = rect.height / 2
        val radius = minOf(radiusX, radiusY)
        val edge = rim.copy(alpha = 0.05f)
        val capsule = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(radius))) }
        val shading = if (nonLinear) {
            // Quadratic ease-out narrows the low-opacity area in the centre.
            val stops = Array(17) { index ->
                val t = index / 16f
                t to rim.copy(alpha = 0.02f + 0.03f * t * (2f - t))
            }
            Brush.radialGradient(*stops, center = rect.center, radius = radius)
        } else {
            Brush.radialGradient(listOf(rim.copy(alpha = 0f), edge), rect.center, radius)
        }
        onDrawBehind {
            clipPath(capsule) {
                // Leave the blurred content visible beneath the accent and the shared rim.
                if (tint != Color.Transparent) drawRect(tint, alpha = 0.5f)
                scale(radiusX / radius, radiusY / radius, rect.center) { drawRect(shading) }
            }
        }
    }
}

internal fun glassMask(bounds: Collection<Rect>, strip: Rect): Path? {
    var mask: Path? = null
    for (target in bounds) {
        if (!target.overlaps(strip)) continue
        val rect = target.translate(-strip.topLeft)
        if (mask == null) mask = Path()
        mask.addRoundRect(RoundRect(rect, CornerRadius(minOf(rect.width, rect.height) / 2)))
    }
    return mask
}
