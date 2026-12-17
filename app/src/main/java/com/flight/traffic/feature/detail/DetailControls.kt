package com.flight.traffic.feature.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R

@Composable
internal fun DetailActions(
    saved: Boolean,
    favoriteEnabled: Boolean,
    onFavorite: () -> Unit,
    reload: Boolean = false,
    onSwitch: (() -> Unit)? = null,
    mapLabel: String? = null,
    mapVisible: Boolean = false,
    onMap: (() -> Unit)? = null,
) {
    Surface(Modifier.padding(end = 8.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
        Row {
            IconToggleButton(saved, { onFavorite() }, Modifier.size(40.dp), enabled = favoriteEnabled) {
                Icon(
                    painterResource(if (saved) R.drawable.ic_favorite_selected else R.drawable.ic_favorite),
                    if (reload) "重载收藏" else stringResource(if (saved) R.string.remove_item else R.string.save_item),
                    Modifier.scale(16f / 19.8f),
                )
            }
            if (onSwitch != null) {
                IconButton(onSwitch, Modifier.size(40.dp)) {
                    Icon(painterResource(R.drawable.ic_transfer), stringResource(R.string.direction_switch), Modifier.size(20.dp))
                }
            }
            if (onMap != null) {
                IconButton(onMap, Modifier.size(40.dp)) {
                    Icon(
                        painterResource(if (mapVisible) R.drawable.ic_map_filled else R.drawable.ic_map),
                        if (mapVisible) "收起地图" else mapLabel,
                        Modifier.size(20.dp),
                    )
                }
            }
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
    val diameter = 32.dp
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
