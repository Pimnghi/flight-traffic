package com.flight.traffic.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flight.traffic.R

@Composable
internal fun DirectionText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    val parts = remember(text) { text.split(" → ", " ↔ ") }
    if (parts.size == 1 || parts.any { it.isBlank() }) {
        Text(text, modifier, color = color, style = style, textAlign = textAlign, maxLines = maxLines)
        return
    }
    val tint = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    val accessible = modifier.clearAndSetSemantics {
        this.text = AnnotatedString(text)
        contentDescription = text.replace(" ↔ ", " 双向往返 ").replace(" → ", " 到 ")
    }
    if (parts.size > 2) {
        // Keep each transfer arrow with the line that follows it.
        FlowRow(accessible) {
            parts.forEachIndexed { index, line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (index > 0) DirectionIcon(false, tint)
                    Text(line, color = tint, style = style)
                }
            }
        }
        return
    }

    // Give short names their natural width and let the longer name use the rest.
    Layout(
        modifier = accessible,
        content = {
            DirectionIcon('↔' in text, tint)
            for (name in parts) {
                Text(name, color = tint, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
            }
        },
    ) { children, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val icon = children[0].measure(loose)
        val space = loose.maxWidth - icon.width
        val endWidth = children[2].maxIntrinsicWidth(loose.maxHeight)
        val start = children[1].measure(loose.copy(maxWidth = space - minOf(space / 2, endWidth)))
        val end = children[2].measure(loose.copy(maxWidth = space - start.width))
        val total = start.width + icon.width + end.width
        val width = maxOf(constraints.minWidth, total)
        val height = maxOf(constraints.minHeight, start.height, icon.height, end.height)
        layout(width, height) {
            var x = if (textAlign == TextAlign.End) width - total else 0
            for (child in listOf(start, icon, end)) {
                child.placeRelative(x, (height - child.height) / 2)
                x += child.width
            }
        }
    }
}

@Composable
private fun DirectionIcon(bidirectional: Boolean, tint: Color) {
    Icon(
        painterResource(if (bidirectional) R.drawable.ic_swap_horiz else R.drawable.ic_arrow_forward),
        contentDescription = null,
        modifier = Modifier.padding(horizontal = 4.dp).size(20.dp),
        tint = tint,
    )
}
