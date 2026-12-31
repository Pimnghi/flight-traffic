package com.flight.traffic.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.flight.traffic.R
import com.flight.traffic.ui.theme.pageHeaderTitle

internal val ActionSize = 44.dp

@Composable
internal fun PageTitle(@StringRes title: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(title),
        // The parent already supplies the 16 dp page margins.
        modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp - 32.dp)
            .fillMaxWidth().padding(start = 18.dp).semantics { heading() },
        style = MaterialTheme.typography.headlineLarge,
    )
}

@Composable
internal fun BackButton(onClick: () -> Unit, label: String = stringResource(R.string.detail_back)) {
    HeaderIconButton(R.drawable.ic_back, label, onClick)
}

@Composable
internal fun HeaderIconButton(
    @androidx.annotation.DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    background: Color = Color.Transparent,
    enabled: Boolean = true,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(ActionSize),
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = if (background == Color.Transparent) MaterialTheme.colorScheme.onSurface else Color.White,
        ),
    ) {
        Box(Modifier.fillMaxSize().glassSurface(tint = background), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = label)
        }
    }
}

@Composable
internal fun MenuChevron(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Icon(
        painter = painterResource(R.drawable.ic_back),
        contentDescription = null,
        modifier = modifier.scale(scaleX = -1f, scaleY = 1f),
        tint = tint,
    )
}

internal val SecondaryContentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)

@Composable
internal fun primaryTitleHeightPx(): Int {
    val line = rememberTextMeasurer().measure(
        stringResource(R.string.settings),
        style = MaterialTheme.typography.headlineLarge,
    ).size.height
    return line + 2 * with(androidx.compose.ui.platform.LocalDensity.current) { 16.dp.roundToPx() }
}

@Composable
internal fun TrafficHeader(
    title: String,
    onBack: () -> Unit,
    backLabel: String = stringResource(R.string.detail_back),
    action: @Composable () -> Unit = {},
) {
    // Chinese fallback fonts can extend beyond the nominal line height.
    val primaryHeight = primaryTitleHeightPx()
    val bottom = LocalHeaderBottom.current
    Box(Modifier.fillMaxWidth().zIndex(1f).onGloballyPositioned {
        bottom?.intValue = it.positionInRoot().y.toInt() + it.size.height
    }, contentAlignment = Alignment.Center) {
        Layout(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 8.dp),
            content = {
                // Match the 16 dp card margin including the outer header inset.
                Box(Modifier.padding(start = 8.dp)) {
                    BackButton(onBack, backLabel)
                }
                Row { action() }
                Text(
                    title, Modifier.semantics { heading() },
                    style = MaterialTheme.typography.pageHeaderTitle,
                    textAlign = TextAlign.Center,
                )
            },
        ) { children, constraints ->
            val width = constraints.maxWidth
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val back = children[0].measure(loose)
            val end = children[1].measure(loose.copy(maxWidth = (width - back.width).coerceAtLeast(0)))
            val label = children[2].measure(loose)
            // Reserve equal space on both sides, even when only one side has an action.
            val stacked = label.width + 2 * maxOf(back.width, end.width) > width
            val controls = maxOf(back.height, end.height)
            // Match the primary title with its top inset and gap before the first card.
            val rowHeight = maxOf(primaryHeight, controls, if (stacked) 0 else label.height)
            val height = if (stacked) rowHeight + label.height else rowHeight
            layout(width, height) {
                back.placeRelative(0, (rowHeight - back.height) / 2)
                end.placeRelative(width - end.width, (rowHeight - end.height) / 2)
                label.placeRelative((width - label.width) / 2, if (stacked) rowHeight else (height - label.height) / 2)
            }
        }
    }
}
