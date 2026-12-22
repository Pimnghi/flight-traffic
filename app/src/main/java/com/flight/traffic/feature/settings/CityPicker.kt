package com.flight.traffic.feature.settings

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.domain.model.City
import com.flight.traffic.feature.detail.DetailPage
import com.flight.traffic.ui.BottomSearchField
import com.flight.traffic.ui.SecondaryLazyColumn
import com.flight.traffic.ui.TrafficHeader
import com.flight.traffic.ui.theme.sectionTitle

@Composable
internal fun CityPicker(current: City, back: () -> Unit, error: @Composable () -> Unit, onSelect: (City) -> Unit) {
    val state = rememberLazyListState()
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var returnToTop by remember { mutableStateOf(false) }
    if (returnToTop) {
        LaunchedEffect(Unit) {
            try {
                // Limit long returns to one viewport, even from the Z group.
                val height = state.layoutInfo.viewportSize.height
                if (state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > height) {
                    state.scrollToItem(0, height)
                }
                state.animateScrollBy(-height.toFloat(), tween(280, easing = LinearOutSlowInEasing))
            } finally {
                returnToTop = false
            }
        }
    }
    val keyword = query.trim()
    val groups = remember(keyword) {
        if (keyword.isEmpty()) cityDirectory else cityDirectory.mapValues { (letter, names) ->
            if (letter.toString().equals(keyword, ignoreCase = true)) names
            else names.filter { keyword in it }
        }.filterValues { it.isNotEmpty() }
    }
    Box(Modifier.fillMaxSize().imePadding()) {
        DetailPage(
            header = { TrafficHeader(stringResource(R.string.settings_city), back) },
            mapLabel = "",
            startAction = {
                BottomSearchField(query, stringResource(R.string.city_search)) {
                    query = it
                    state.requestScrollToItem(0)
                }
            },
        ) { padding ->
            error()
            SecondaryLazyColumn(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                state = state,
                contentPadding = padding,
                verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
            ) {
                if (keyword.isEmpty()) item(key = "current") {
                    Column {
                        Surface(shape = MaterialTheme.shapes.large) {
                            SettingValueRow(stringResource(R.string.settings_current_city), current.label)
                        }
                        CardNote(stringResource(R.string.city_only))
                    }
                }
                if (groups.isEmpty()) item { CardNote(stringResource(R.string.city_no_results)) }
                groups.forEach { (letter, names) ->
                    item(key = letter.toString()) {
                        Column(verticalArrangement = Arrangement.spacedBy(SettingsNoteGap)) {
                            Text(
                                letter.toString(),
                                Modifier.padding(start = SettingsTextInset).semantics { heading() },
                                style = MaterialTheme.typography.sectionTitle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(shape = MaterialTheme.shapes.large) {
                                Column {
                                    names.forEachIndexed { index, name ->
                                        if (index > 0) {
                                            HorizontalDivider(
                                                Modifier.padding(horizontal = SettingsTextInset),
                                            )
                                        }
                                        CityRow(name, current) { city ->
                                            onSelect(city)
                                            focus.clearFocus()
                                            query = ""
                                            returnToTop = true
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CityRow(name: String, current: City, onSelect: (City) -> Unit) {
    val city = City.entries.find { it.label == name }
    val action = if (city == null) {
        Modifier.semantics(mergeDescendants = true) { disabled() }
    } else {
        Modifier.selectable(city == current, role = Role.RadioButton) { onSelect(city) }
    }
    Row(
        Modifier.fillMaxWidth().then(action).heightIn(min = 48.dp)
            .padding(horizontal = SettingsTextInset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name, Modifier.weight(1f),
            style = if (city != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            color = if (city == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        )
        if (city != null) RadioButton(city == current, onClick = null)
    }
}
