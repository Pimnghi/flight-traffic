package com.flight.traffic.ui

import android.graphics.BlendMode
import android.graphics.LinearGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

internal val LocalHeaderBottom = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.MutableIntState?> { null }

@Composable
private fun headerOverlap(underHeader: Boolean): Dp {
    if (!underHeader) return 0.dp
    val height = LocalHeaderBottom.current?.intValue?.takeIf { it > 0 } ?: primaryTitleHeightPx()
    return with(LocalDensity.current) { height.toDp() }
}

internal val MapListGap = 16.dp

@Composable
internal fun SecondaryLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = SecondaryContentPadding,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    underHeader: Boolean = true,
    underMap: Boolean = false,
    content: LazyListScope.() -> Unit,
) {
    val overlap = if (underMap) MapListGap else headerOverlap(underHeader)
    LazyColumn(
        modifier = modifier.scrollUnderHeader(state, overlap, underMap),
        state = state,
        contentPadding = object : PaddingValues by contentPadding {
            override fun calculateTopPadding() = contentPadding.calculateTopPadding() + overlap
        },
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

@Composable
internal fun Modifier.secondaryScroll(underHeader: Boolean = true): Modifier {
    val state = rememberScrollState()
    val overlap = headerOverlap(underHeader)
    return scrollUnderHeader(state, overlap).verticalScroll(state).padding(top = overlap)
}

@Composable
private fun Modifier.scrollUnderHeader(state: ScrollableState, overlap: Dp, underMap: Boolean = false): Modifier {
    if (overlap == 0.dp) return this
    // Extend the viewport behind the header. Matching scrollable padding keeps the first
    // item and the scroll range in their original positions.
    return layout { measurable, constraints ->
        val inset = overlap.roundToPx()
        val child = measurable.measure(constraints.offset(vertical = inset))
        layout(child.width, child.height - inset) { child.place(0, -inset) }
    }.then(
        if (underMap) Modifier.progressiveEdge(overlap, bottom = false) { state.canScrollBackward }
        else Modifier.headerBlur(overlap, state)
    )
}

@Composable
private fun Modifier.headerBlur(height: Dp, state: ScrollableState): Modifier {
    val background = MaterialTheme.colorScheme.background
    return drawWithCache {
        val extent = height.roundToPx()
        if (!state.canScrollBackward || extent <= 0 || size.height <= extent || size.width < 1f) {
            return@drawWithCache onDrawWithContent { drawContent() }
        }
        // Feather only the inner edge so a one-pixel stroke cannot disappear in one frame.
        val seam = extent.toFloat()
        val opaque = (seam - 6.dp.toPx()).coerceAtLeast(0f)
        if (Build.VERSION.SDK_INT < 31) {
            val tint = Brush.verticalGradient(
                listOf(background.copy(alpha = 0.94f), background.copy(alpha = 0f)),
                startY = opaque, endY = seam,
            )
            return@drawWithCache onDrawWithContent {
                drawContent()
                clipRect(bottom = seam) { drawRect(tint) }
            }
        }
        val radius = GlassBlurRadius.toPx()
        val source = obtainGraphicsLayer()
        // Clamp must sample the page background above the viewport, not the first
        // visible row of a moving glyph. Keep real content below the lower seam.
        val padding = kotlin.math.ceil(radius * 3).toInt()
        val strip = IntSize(size.width.toInt(), extent + 2 * padding)
        val header = obtainGraphicsLayer().apply {
            renderEffect = maskedBlur(radius, opaque + padding, seam + padding)
        }
        onDrawWithContent {
            source.record { this@onDrawWithContent.drawContent() }
            drawLayer(source)
            header.record(size = strip) {
                drawRect(background)
                translate(top = padding.toFloat()) {
                    clipRect(top = 0f) { drawLayer(source) }
                }
            }
            clipRect(bottom = seam) {
                translate(top = -padding.toFloat()) { drawLayer(header) }
            }
        }
    }
}

@Composable
internal fun Modifier.actionBarBackdrop(height: Dp): Modifier =
    if (height > 0.dp) progressiveEdge(height, bottom = true) { true } else this

// The seam touches the clear body. The strongest blur ends at the controls' centre line.
@Composable
internal fun Modifier.progressiveEdge(height: Dp, bottom: Boolean, mapHandle: Boolean = false, enabled: () -> Boolean): Modifier {
    val background = MaterialTheme.colorScheme.background
    val controls = if (mapHandle) null else LocalGlassBounds.current
    val origin = remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { origin.value = it.positionInRoot() }.drawWithCache {
        val extent = height.roundToPx()
        val band = if (bottom) extent / 2 else extent
        if (!enabled() || band == 0 || size.width < 1f || size.height <= extent) {
            return@drawWithCache onDrawWithContent { drawContent() }
        }
        val start = if (bottom) size.height - extent else 0f
        val end = start + band
        val blur = Build.VERSION.SDK_INT >= 31
        val source = if (blur) obtainGraphicsLayer() else null
        val mask = if (blur && controls != null) glassMask(
            controls.values,
            Rect(origin.value + Offset(0f, start), size.copy(height = extent.toFloat())),
        ) else null
        val glassRadius = GlassBlurRadius.toPx()
        // Pad the kernel on both sides of the strip. Clamping a passing glyph at
        // the strip edge otherwise spreads a single dark row across the button.
        val padding = kotlin.math.ceil(glassRadius * 3).toInt()
        val glass = mask?.let {
            obtainGraphicsLayer().apply { renderEffect = BlurEffect(glassRadius, glassRadius, TileMode.Clamp) }
        }
        val layers = if (Build.VERSION.SDK_INT >= 31) {
            val radii = listOf(1.5.dp, 3.5.dp, 6.dp)
            val step = band.toFloat() / radii.size
            radii.mapIndexed { index, radius ->
                val seam = if (bottom) step * index else band - step * index
                val opaque = if (bottom) seam + step else seam - step
                val effect = maskedBlur(radius.toPx(), opaque, seam)
                obtainGraphicsLayer().apply { renderEffect = effect }
            }
        } else emptyList()
        val edge = background.copy(alpha = if (blur || mapHandle) 0f else 0.88f)
        val peak = if (mapHandle) background.copy(alpha = if (blur) 0.25f else 0.65f) else background
        val tint = Brush.verticalGradient(
            if (bottom) listOf(edge, peak) else listOf(peak, edge),
            startY = start, endY = end,
        )
        val strip = IntSize(size.width.toInt(), band)
        onDrawWithContent {
            if (source != null) {
                source.record { this@onDrawWithContent.drawContent() }
                drawLayer(source)
                for (layer in layers) {
                    layer.record(size = strip) {
                        drawRect(background)
                        translate(top = -start) { drawLayer(source) }
                    }
                    clipRect(top = start, bottom = end) {
                        translate(top = start) { drawLayer(layer) }
                    }
                }
            } else {
                drawContent()
            }
            // Below the button centres the background is solid, just like above the title.
            clipRect(top = start, bottom = if (bottom) size.height else end) { drawRect(tint) }
            if (source != null && glass != null && mask != null) {
                // Read the original layer, never the composited edge blur.
                glass.record(size = IntSize(strip.width, extent + 2 * padding)) {
                    drawRect(background)
                    translate(top = padding - start) { drawLayer(source) }
                }
                translate(top = start) {
                    clipPath(mask) {
                        translate(top = -padding.toFloat()) { drawLayer(glass) }
                    }
                }
            }
        }
    }
}

@RequiresApi(31)
private fun maskedBlur(radius: Float, opaque: Float, seam: Float): androidx.compose.ui.graphics.RenderEffect {
    val mask = LinearGradient(
        0f, opaque, 0f, seam, android.graphics.Color.BLACK, android.graphics.Color.TRANSPARENT,
        Shader.TileMode.CLAMP,
    )
    return RenderEffect.createBlendModeEffect(
        RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP),
        RenderEffect.createShaderEffect(mask),
        BlendMode.DST_IN,
    ).asComposeRenderEffect()
}
