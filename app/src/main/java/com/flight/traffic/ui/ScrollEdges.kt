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

@Composable
private fun headerOverlap(underHeader: Boolean): Dp {
    if (!underHeader) return 0.dp
    val height = primaryTitleHeightPx()
    return with(LocalDensity.current) { (height / 2).toDp() }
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
        modifier = modifier.scrollUnderHeader(state, overlap),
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
private fun Modifier.scrollUnderHeader(state: ScrollableState, overlap: Dp): Modifier {
    if (overlap == 0.dp) return this
    // Extend the viewport behind the header. Matching scrollable padding keeps the first
    // item and the scroll range in their original positions.
    return layout { measurable, constraints ->
        val inset = overlap.roundToPx()
        val child = measurable.measure(constraints.offset(vertical = inset))
        layout(child.width, child.height - inset) { child.place(0, -inset) }
    }.progressiveEdge(overlap, bottom = false) { state.canScrollBackward }
}

@Composable
internal fun Modifier.actionBarBackdrop(height: Dp): Modifier =
    if (height > 0.dp) progressiveEdge(height, bottom = true) { true } else this

// The seam touches the clear body. The strongest blur ends at the controls' centre line.
@Composable
private fun Modifier.progressiveEdge(height: Dp, bottom: Boolean, enabled: () -> Boolean): Modifier {
    val background = MaterialTheme.colorScheme.background
    return drawWithCache {
        val extent = height.roundToPx()
        val band = if (bottom) extent / 2 else extent
        if (!enabled() || band == 0 || size.width < 1f || size.height <= extent) {
            return@drawWithCache onDrawWithContent { drawContent() }
        }
        val start = if (bottom) size.height - extent else 0f
        val end = start + band
        val blur = Build.VERSION.SDK_INT >= 31
        val source = if (blur) obtainGraphicsLayer() else null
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
        val edge = background.copy(alpha = if (blur) 0f else 0.88f)
        val tint = Brush.verticalGradient(
            if (bottom) listOf(edge, background) else listOf(background, edge),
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
