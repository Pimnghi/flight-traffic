package com.flight.traffic.feature.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.layout.layout
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.ui.ActionSize
import com.flight.traffic.ui.HeaderIconButton
import com.flight.traffic.ui.MapListGap
import com.flight.traffic.ui.glassSurface
import com.flight.traffic.ui.actionBarBackdrop
import com.flight.traffic.ui.primaryTitleHeightPx

private val LocalPageHeightPx = compositionLocalOf { 0 }

@Composable
internal fun ExpandedMap(content: @Composable () -> Unit) {
    val pageHeight = LocalPageHeightPx.current
    Box(Modifier.fillMaxWidth().layout { measurable, constraints ->
        // The column has already measured the header, including any wrapped title.
        val remaining = constraints.maxHeight
        val height = (remaining - pageHeight / 2).coerceAtLeast(0)
        val map = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(map.width, height) { map.place(0, 0) }
    }) { content() }
    Spacer(Modifier.height(MapListGap))
}

@Composable
internal fun DetailPage(
    loading: Boolean = false,
    onSwitch: (() -> Unit)? = null,
    startAction: (@Composable () -> Unit)? = null,
    mapLabel: String,
    mapVisible: Boolean = false,
    mapEnabled: Boolean = true,
    showActionBackdrop: Boolean = true,
    onMap: (() -> Unit)? = null,
    header: @Composable () -> Unit,
    content: @Composable ColumnScope.(PaddingValues) -> Unit,
) {
    val hasActions = startAction != null || (!loading && (onSwitch != null || onMap != null))
    val barHeight = if (hasActions) {
        val pixels = primaryTitleHeightPx()
        with(LocalDensity.current) { pixels.toDp() }
    } else 0.dp
    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().actionBarBackdrop(if (showActionBackdrop) barHeight else 0.dp)) {
            CompositionLocalProvider(LocalPageHeightPx provides constraints.maxHeight) {
                com.flight.traffic.ui.LoadingPage(loading, header) {
                    content(PaddingValues(start = 16.dp, end = 16.dp, bottom = barHeight + 16.dp))
                }
            }
        }
        if (hasActions) {
            Box(
                Modifier.align(Alignment.BottomCenter).widthIn(max = 600.dp).fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    .height(barHeight).padding(horizontal = 16.dp),
            ) {
                if (startAction != null) {
                    Box(Modifier.align(Alignment.CenterStart)) { startAction() }
                } else if (onSwitch != null) {
                    Box(Modifier.align(Alignment.CenterStart)) {
                        HeaderIconButton(R.drawable.ic_transfer, stringResource(R.string.direction_switch), onSwitch)
                    }
                }
                if (onMap != null) {
                    Box(Modifier.align(Alignment.CenterEnd)) {
                        HeaderIconButton(
                            if (mapVisible) R.drawable.ic_map_filled else R.drawable.ic_map,
                            if (mapVisible) "收起地图" else mapLabel,
                            onMap, enabled = mapEnabled,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DetailFavorite(
    saved: Boolean,
    favoriteEnabled: Boolean,
    onFavorite: () -> Unit,
    reload: Boolean = false,
    label: String = stringResource(if (saved) R.string.remove_item else R.string.save_item),
) {
    val background = if (saved) MaterialTheme.colorScheme.primary else Color.Transparent
    Surface(
        Modifier.padding(end = 8.dp).size(ActionSize).glassSurface(tint = background),
        shape = CircleShape,
        color = Color.Transparent,
    ) {
        IconToggleButton(saved, { onFavorite() }, Modifier.fillMaxSize(), enabled = favoriteEnabled) {
            Icon(
                painterResource(if (saved) R.drawable.ic_favorite_selected else R.drawable.ic_favorite),
                if (reload) "重载收藏" else label,
                Modifier.scale(16f / 19.8f),
                tint = if (saved) Color.White else LocalContentColor.current,
            )
        }
    }
}

@Composable
internal fun StopNodeRow(
    index: Int,
    lastIndex: Int,
    modifier: Modifier = Modifier,
    insets: PaddingValues = PaddingValues(horizontal = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    TimelineRow(
        first = index == 0,
        last = index == lastIndex,
        modifier = modifier,
        insets = insets,
        number = index + 1,
        content = content,
    )
}

@Composable
internal fun TimelineRow(
    first: Boolean,
    last: Boolean,
    insets: PaddingValues,
    modifier: Modifier = Modifier,
    number: Int? = null,
    showNode: Boolean = true,
    filled: Boolean = first || last,
    dashedBefore: Boolean = false,
    dashedAfter: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val diameter = 20.dp
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).padding(insets)
            .drawBehind {
                val x = diameter.toPx() / 2
                val start = if (first) center.y else 0f
                val end = if (last) center.y else size.height
                fun connect(from: Float, to: Float, dashed: Boolean) {
                    drawLine(
                        color = if (dashed) colors.outline else colors.primary,
                        start = Offset(x, from),
                        end = Offset(x, to),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = if (dashed) {
                            PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                        } else null,
                    )
                }
                if (dashedBefore == dashedAfter) {
                    connect(start, end, dashedBefore)
                } else {
                    if (!first) connect(start, center.y, dashedBefore)
                    if (!last) connect(center.y, end, dashedAfter)
                }
            }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showNode) {
            Surface(
                shape = CircleShape,
                color = if (filled) colors.primary else colors.surface,
                contentColor = if (filled) colors.onPrimary else colors.primary,
                border = BorderStroke(2.dp, colors.primary),
            ) {
                Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
                    if (number != null) {
                        Text(number.toString(), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        } else {
            Spacer(Modifier.width(diameter))
        }
        content()
    }
}
