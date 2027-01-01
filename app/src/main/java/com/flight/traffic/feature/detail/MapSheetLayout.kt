package com.flight.traffic.feature.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.Dp
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS
import com.flight.traffic.ui.progressiveEdge

internal val LocalMapBottomClipPx = compositionLocalOf { 0 }

internal fun PaddingValues.aboveMap(height: Dp): PaddingValues {
    if (height <= 0.dp) return this
    return object : PaddingValues by this {
        override fun calculateBottomPadding() = maxOf(this@aboveMap.calculateBottomPadding(), height + 16.dp)
    }
}

@Composable
internal fun MapSheetLayout(
    hasMap: Boolean,
    onBack: () -> Unit,
    mapContent: @Composable () -> Unit,
    closeLabel: String = "收起地图",
    initialWindowFraction: Float = 1f,
    mapAlignment: Alignment.Vertical = Alignment.Top,
    page: @Composable (open: () -> Unit, back: () -> Unit, header: Modifier, sheetHeight: Dp) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var draggedFraction by rememberSaveable { mutableStateOf<Float?>(null) }
    var headerHeight by remember { mutableIntStateOf(0) }
    val close = { open = false }
    LaunchedEffect(hasMap) { if (!hasMap) close() }
    var sheetHeight by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        // Only the page controls need a safe bottom. The map extends behind the gesture bar.
        val bottom = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
        val overlap = (sheetHeight - bottom.getBottom(LocalDensity.current)).coerceAtLeast(0)
        Box(Modifier.fillMaxSize().windowInsetsPadding(bottom)) {
            page(
                {
                    if (!open) draggedFraction = null
                    open = true
                },
                { if (open) close() else onBack() },
                Modifier.zIndex(1f).testTag("mapSheetHeader").onSizeChanged { headerHeight = it.height },
                if (open && hasMap) with(LocalDensity.current) { overlap.toDp() } else 0.dp,
            )
        }
        BackHandler(open, close)
        val top = with(LocalDensity.current) { headerHeight.toDp() }
        BoxWithConstraints(Modifier.fillMaxSize().padding(top = top), contentAlignment = Alignment.BottomCenter) {
            val available = constraints.maxHeight.coerceAtLeast(1).toFloat()
            val expandedHeight = maxHeight
            val windowHeight = LocalWindowInfo.current.containerSize.height
            val initial = (windowHeight * initialWindowFraction / available).coerceAtMost(1f)
            val minimum = (144.dp / maxHeight).coerceIn(0f, initial)
            val drag = rememberDraggableState { delta ->
                draggedFraction = ((draggedFraction ?: initial) - delta / available).coerceIn(0f, 1f)
            }
            AnimatedVisibility(
                visible = open && hasMap && headerHeight > 0,
                enter = slideInVertically(tween(PAGE_SLIDE_MS)) { it },
                exit = slideOutVertically(tween(PAGE_SLIDE_MS)) { it },
            ) {
                Surface(
                    Modifier.fillMaxWidth().fillMaxHeight((draggedFraction ?: initial).coerceAtLeast(minimum))
                        .onSizeChanged { sheetHeight = it.height }
                        .testTag("mapSheet"),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                ) {
                    // Clip the moving sheet without resizing the native map or refitting its camera.
                    Box(Modifier.fillMaxSize().clipToBounds()) {
                        if (hasMap) {
                            Box(Modifier.fillMaxSize().progressiveEdge(48.dp, bottom = false, mapHandle = true) { true }) {
                                Box(
                                    Modifier.fillMaxSize().wrapContentHeight(mapAlignment, unbounded = true)
                                        .height(expandedHeight),
                                ) {
                                    val mapHeight = available.toInt()
                                    val visibleHeight = sheetHeight.takeIf { it > 0 } ?: mapHeight
                                    val bottomClip = mapHeight + mapAlignment.align(mapHeight, visibleHeight) - visibleHeight
                                    CompositionLocalProvider(LocalMapBottomClipPx provides bottomClip.coerceAtLeast(0)) {
                                        mapContent()
                                    }
                                }
                            }
                        }
                        Box(
                            Modifier.align(Alignment.TopCenter).size(96.dp, 48.dp)
                                .draggable(drag, Orientation.Vertical, onDragStopped = {
                                    val fraction = draggedFraction ?: initial
                                    if (fraction < minimum / 2) {
                                        close()
                                    } else draggedFraction = fraction.coerceAtLeast(minimum)
                                })
                                .clickable(onClick = close)
                                .semantics { contentDescription = closeLabel },
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                Modifier.size(40.dp, 4.dp),
                                shadowElevation = 2.dp,
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            ) {}
                        }
                    }
                }
            }
        }
    }
}
