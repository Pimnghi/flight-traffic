package com.flight.traffic.feature.navigation

import androidx.compose.animation.core.animate
import androidx.compose.animation.Crossfade
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable
internal fun FloatingTabBar(
    selected: Tab,
    onClick: (Tab) -> Unit,
    onCross: () -> Unit,
    onSnap: (Tab) -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth()
            .windowInsetsPadding(NavigationBarDefaults.windowInsets)
            .padding(bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        SlidingTabBar(
            items = Tab.entries.map { SlidingTab(it.label, it.icon, it.selectedIcon) },
            selected = selected.ordinal,
            height = 64.dp,
            indicatorTag = "floatingIndicator",
            onClick = { onClick(Tab.entries[it]) },
            onCross = onCross,
            onSnap = { onSnap(Tab.entries[it]) },
        )
    }
}

internal data class SlidingTab(
    val label: Int,
    val icon: Int? = null,
    val selectedIcon: Int? = icon,
    val description: String? = null,
)

@Composable
internal fun SlidingTabBar(
    items: List<SlidingTab>,
    selected: Int,
    height: Dp,
    indicatorTag: String,
    onClick: (Int) -> Unit,
    onCross: () -> Unit,
    onSnap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = height / 64.dp
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val border = if (dark) Color(0x08FFFFFF) else Color(0x08000000)
    val indicator = colors.primary.copy(alpha = if (dark) 0x15 / 255f else 0x10 / 255f)
    Surface(
        modifier = modifier.width(86.dp * scale * items.size).height(height),
        shape = CircleShape,
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp * scale, border),
    ) {
        var position by remember { mutableFloatStateOf(selected.toFloat()) }
        var dragging by remember { mutableStateOf(false) }
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
        var track by remember { mutableStateOf(Rect.Zero) }
        var slider by remember { mutableStateOf(IntSize.Zero) }
        val icons = remember { androidx.compose.runtime.mutableStateMapOf<Int, Rect>() }
        val preview by remember(direction) {
            derivedStateOf {
                if (!dragging) return@derivedStateOf null
                val candidate = position.roundToInt()
                val icon = icons[candidate] ?: return@derivedStateOf null
                val width = slider.width.toFloat()
                val height = slider.height.toFloat()
                val start = if (direction > 0) track.left else track.right - width
                val left = start + direction * position * width
                val radius = minOf(width, height) / 2f
                val capsule = RoundRect(
                    Rect(left, track.top, left + width, track.top + height),
                    CornerRadius(radius),
                )
                // A convex capsule encloses the icon only when all four corners fit.
                candidate.takeIf {
                    icon.topLeft in capsule && icon.topRight in capsule &&
                        icon.bottomLeft in capsule && icon.bottomRight in capsule
                }
            }
        }
        // A short drag can start and end between frames without changing tabs.
        var release by remember { mutableIntStateOf(0) }
        val cross by rememberUpdatedState(onCross)
        val snap by rememberUpdatedState(onSnap)
        LaunchedEffect(selected, dragging, release) {
            if (!dragging && position != selected.toFloat()) {
                animate(position, selected.toFloat(), animationSpec = tween(PAGE_SLIDE_MS)) { value, _ ->
                    if (!dragging) position = value
                }
            }
        }
        Box(Modifier.padding(4.dp * scale)) {
            Spacer(
                Modifier.fillMaxHeight().fillMaxWidth(1f / items.size)
                    .onSizeChanged { slider = it }
                    .graphicsLayer { translationX = direction * position * size.width }
                    .testTag(indicatorTag)
                    .background(indicator, CircleShape),
            )
            Row(Modifier.fillMaxSize().selectableGroup().onGloballyPositioned {
                track = Rect(it.positionInRoot(), it.size.toSize())
            }) {
                items.indices.forEach { tab ->
                    val gesture = if (tab != selected) Modifier else Modifier.pointerInput(tab, direction) {
                        var offset = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragging = true
                                offset = position
                            },
                            onHorizontalDrag = { _, delta ->
                                offset += direction * delta / size.width
                                val previous = preview
                                position = offset.coerceIn(0f, items.lastIndex.toFloat())
                                val covered = preview
                                if (covered != null && covered != previous) cross()
                            },
                            onDragCancel = {
                                dragging = false
                                release++
                            },
                            onDragEnd = {
                                val nearest = position.roundToInt()
                                if (nearest != tab) snap(nearest)
                                dragging = false
                                release++
                            },
                        )
                    }
                    FloatingTab(
                        tab = items[tab],
                        factor = scale,
                        selected = (if (dragging) preview else selected) == tab,
                        modifier = Modifier.weight(1f).then(gesture),
                        onIconBounds = { icons[tab] = it },
                        onClick = { onClick(tab) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingTab(
    tab: SlidingTab,
    factor: Float,
    selected: Boolean,
    modifier: Modifier,
    onIconBounds: (Rect) -> Unit,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxHeight().clip(CircleShape)
            .semantics { tab.description?.let { contentDescription = it } }
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp * factor),
        ) {
            Crossfade(
                targetState = selected,
                modifier = Modifier.onGloballyPositioned {
                    onIconBounds(Rect(it.positionInRoot(), it.size.toSize()))
                },
                animationSpec = tween(PAGE_SLIDE_MS),
                label = "Tab content",
            ) { filled ->
                val icon = if (filled) tab.selectedIcon else tab.icon
                val tint = if (filled) colors.onSecondaryContainer else colors.onSurfaceVariant
                if (icon == null) {
                    val style = MaterialTheme.typography.labelLarge
                    val fontScale = LocalDensity.current.fontScale
                    val scale = fontScale.coerceAtMost(1.15f) / fontScale
                    Text(
                        stringResource(tab.label),
                        style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
                        color = tint,
                        maxLines = 1,
                    )
                } else {
                    Icon(painterResource(icon), null, Modifier.size(24.dp * factor), tint)
                }
            }
            if (tab.icon != null) {
                val style = MaterialTheme.typography.labelMedium
                val scale = factor * LocalDensity.current.fontScale.coerceAtMost(1.3f) / LocalDensity.current.fontScale
                Text(
                    stringResource(tab.label),
                    style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
                    color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
