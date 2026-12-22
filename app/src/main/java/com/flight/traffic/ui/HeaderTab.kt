package com.flight.traffic.ui

import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.flight.traffic.feature.navigation.SlidingTab
import com.flight.traffic.feature.navigation.SlidingTabBar

@Composable
internal fun HeaderTabs(
    items: List<SlidingTab>,
    selected: Int,
    indicatorTag: String,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    val view = LocalView.current
    val tick: () -> Unit = { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
    SlidingTabBar(
        modifier = modifier,
        items = items,
        selected = selected,
        height = 40.dp,
        indicatorTag = indicatorTag,
        onClick = {
            if (it != selected) {
                onSelect(it)
                tick()
            }
        },
        onCross = tick,
        onSnap = { if (it != selected) onSelect(it) },
    )
}
