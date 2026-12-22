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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize

internal val LocalGlassBounds = staticCompositionLocalOf<MutableMap<Any, Rect>?> { null }

@Composable
internal fun GlassHost(content: @Composable () -> Unit) {
    val bounds = remember { mutableStateMapOf<Any, Rect>() }
    CompositionLocalProvider(LocalGlassBounds provides bounds, content = content)
}

@Composable
internal fun Modifier.glassSurface(): Modifier {
    val bounds = LocalGlassBounds.current
    val surface = MaterialTheme.colorScheme.surface
    val rim = if (surface.luminance() < 0.5f) Color.White else Color.Black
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
        val clear = rim.copy(alpha = 0f)
        val edge = rim.copy(alpha = 0.06f)
        val fill = surface.copy(alpha = 0.5f)
        val capsule = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(radius))) }
        val shading = Brush.radialGradient(listOf(clear, edge), rect.center, radius)
        onDrawBehind {
            drawRoundRect(fill, cornerRadius = CornerRadius(radius))
            clipPath(capsule) {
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
