package com.flight.traffic.feature.navigation

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.PathEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

// Two joined cubic segments for the emphasized horizontal expansion.
private val indicatorCurve = PathEasing(
    Path().apply {
        moveTo(0f, 0f)
        cubicTo(0.05f, 0f, 0.133333f, 0.06f, 0.166666f, 0.4f)
        cubicTo(0.208333f, 0.82f, 0.25f, 1f, 1f, 1f)
    },
)

@Composable
internal fun FloatingTabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val border = if (dark) Color(0x08FFFFFF) else Color(0x08000000)
    val indicator = colors.primary.copy(alpha = if (dark) 0x15 / 255f else 0x10 / 255f)
    Box(
        modifier = Modifier.fillMaxWidth()
            .windowInsetsPadding(NavigationBarDefaults.windowInsets)
            .padding(bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.width(86.dp * Tab.entries.size).height(64.dp),
            shape = CircleShape,
            color = colors.surfaceContainer,
            border = BorderStroke(1.dp, border),
        ) {
            Row(Modifier.padding(4.dp).selectableGroup()) {
                Tab.entries.forEach { tab ->
                    FloatingTab(tab, selected == tab, indicator, Modifier.weight(1f)) { onSelect(tab) }
                }
            }
        }
    }
}

@Composable
private fun FloatingTab(
    tab: Tab,
    selected: Boolean,
    indicator: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val progress by animateFloatAsState(
        if (selected) 1f else 0f, tween(500, easing = LinearEasing), label = "tab expansion",
    )
    val opacity by animateFloatAsState(
        if (selected) 1f else 0f, tween(100, easing = LinearEasing), label = "tab fade",
    )
    Box(
        modifier.fillMaxHeight().clip(CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier.matchParentSize().graphicsLayer {
                scaleX = 0.5f + 0.5f * indicatorCurve.transform(progress)
                alpha = opacity
            }.background(indicator, CircleShape),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                painterResource(if (selected) tab.selectedIcon else tab.icon),
                contentDescription = null,
                tint = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            )
            val style = MaterialTheme.typography.labelMedium
            val scale = LocalDensity.current.fontScale.coerceAtMost(1.3f) / LocalDensity.current.fontScale
            Text(
                stringResource(tab.label),
                style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
                color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
