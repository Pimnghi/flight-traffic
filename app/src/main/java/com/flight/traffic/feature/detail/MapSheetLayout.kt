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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.Dp
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS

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
    page: @Composable (open: () -> Unit, back: () -> Unit, header: Modifier, sheetHeight: Dp) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var fraction by rememberSaveable { mutableFloatStateOf(1f) }
    var headerHeight by remember { mutableIntStateOf(0) }
    val close = { open = false }
    LaunchedEffect(hasMap) { if (!hasMap) close() }
    var sheetHeight by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        page(
            { fraction = 1f; open = true },
            { if (open) close() else onBack() },
            Modifier.zIndex(1f).testTag("mapSheetHeader").onSizeChanged { headerHeight = it.height },
            if (open && hasMap) with(LocalDensity.current) { sheetHeight.toDp() } else 0.dp,
        )
        BackHandler(open, close)
        val top = with(LocalDensity.current) { headerHeight.toDp() }
        BoxWithConstraints(Modifier.fillMaxSize().padding(top = top), contentAlignment = Alignment.BottomCenter) {
            val available = constraints.maxHeight.coerceAtLeast(1).toFloat()
            val expandedHeight = maxHeight
            val minimum = (144.dp / maxHeight).coerceIn(0f, 1f)
            val drag = rememberDraggableState { delta ->
                fraction = (fraction - delta / available).coerceIn(0f, 1f)
            }
            AnimatedVisibility(
                visible = open && hasMap && headerHeight > 0,
                enter = slideInVertically(tween(PAGE_SLIDE_MS)) { it },
                exit = slideOutVertically(tween(PAGE_SLIDE_MS)) { it },
            ) {
                Surface(
                    Modifier.fillMaxWidth().fillMaxHeight(fraction.coerceAtLeast(minimum)).onSizeChanged { sheetHeight = it.height }
                        .testTag("mapSheet"),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                ) {
                    // Clip the moving sheet without resizing the native map or refitting its camera.
                    Column(
                        Modifier.fillMaxSize().clipToBounds()
                            .wrapContentHeight(Alignment.Top, unbounded = true)
                            .height(expandedHeight),
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(48.dp)
                                .draggable(drag, Orientation.Vertical, onDragStopped = {
                                    if (fraction < minimum / 2) {
                                        close()
                                    } else fraction = fraction.coerceAtLeast(minimum)
                                })
                                .clickable(onClick = close)
                                .semantics { contentDescription = closeLabel },
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                Modifier.size(40.dp, 4.dp),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            ) {}
                        }
                        if (hasMap) {
                            mapContent()
                        }
                    }
                }
            }
        }
    }
}
