package com.flight.traffic.feature.settings

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import com.flight.traffic.ui.SecondaryContentPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import com.flight.traffic.ui.SecondaryLazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flight.traffic.R
import com.flight.traffic.domain.model.City
import com.flight.traffic.ui.theme.sectionTitle

private val initials = cityDirectory.keys.toList()
private val indexInset = 10.dp
private val indexWidth = 32.dp
private val pageInset = 16.dp
private val cityEndInset = indexWidth + indexInset - pageInset

@Composable
internal fun CityPicker(current: City, onSelect: (City) -> Unit) {
    val state = rememberLazyListState()
    Box(Modifier.widthIn(max = 600.dp).fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        SecondaryLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = state,
            contentPadding = SecondaryContentPadding,
            verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
        ) {
            item(key = "current") {
                SettingsGroup(R.string.settings_current_city) {
                    Column {
                        Surface(shape = MaterialTheme.shapes.large) {
                            CityRow(current.label, current, onSelect)
                        }
                        CardNote(stringResource(R.string.city_only))
                    }
                }
            }
            cityDirectory.forEach { (letter, names) ->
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
                                            Modifier.padding(start = SettingsTextInset, end = cityEndInset),
                                        )
                                    }
                                    CityRow(name, current, onSelect)
                                }
                            }
                        }
                    }
                }
            }
        }
        AlphabetIndex(state)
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
            .padding(start = SettingsTextInset, end = cityEndInset, top = 10.dp, bottom = 10.dp),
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

@Composable
private fun AlphabetIndex(state: LazyListState) {
    val active = initials.getOrNull(state.firstVisibleItemIndex - 1)
    BoxWithConstraints(
        Modifier.padding(end = indexInset).width(indexWidth).fillMaxHeight().padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val slot = (maxHeight / initials.size).coerceAtMost(24.dp)
        val font = (slot.value * 0.74f).coerceAtMost(12f).sp
        Column(
            Modifier.fillMaxWidth().height(slot * initials.size).pointerInput(state) {
                awaitEachGesture {
                    var previous = -1
                    fun jump(y: Float) {
                        val index = (y * initials.size / size.height).toInt().coerceIn(initials.indices)
                        if (index == previous) return
                        previous = index
                        state.requestScrollToItem(index + 1)
                    }
                    val down = awaitFirstDown()
                    down.consume()
                    jump(down.position.y)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        // Fast swipes can reach the final letter only on pointer up.
                        jump(change.position.y)
                        change.consume()
                        if (!change.pressed) break
                    }
                }
            },
        ) {
            initials.forEachIndexed { index, letter ->
                val color = MaterialTheme.colorScheme.primary
                Box(
                    Modifier.weight(1f).fillMaxWidth().semantics(mergeDescendants = true) {
                        onClick {
                            state.requestScrollToItem(index + 1)
                            true
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        letter.toString(),
                        fontSize = font,
                        lineHeight = font,
                        color = if (letter == active) color else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
