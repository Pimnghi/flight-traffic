package com.flight.traffic.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.domain.model.City
import com.flight.traffic.feature.detail.DetailPage
import com.flight.traffic.ui.SecondaryLazyColumn
import com.flight.traffic.ui.TrafficHeader
import com.flight.traffic.ui.theme.sectionTitle

@Composable
internal fun CityPicker(current: City, back: () -> Unit, error: @Composable () -> Unit, onSelect: (City) -> Unit) {
    val state = rememberLazyListState()
    var query by rememberSaveable { mutableStateOf("") }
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
                CitySearch(query) {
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
                                        CityRow(name, current, onSelect)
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
private fun CitySearch(query: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.city_search)
    BasicTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(40.dp)
            .background(colors.surface, CircleShape).semantics { contentDescription = label },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        decorationBox = { input ->
            Row(
                Modifier.fillMaxSize().padding(horizontal = SettingsTextInset),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(painterResource(R.drawable.ic_search), null, Modifier.size(20.dp), colors.onSurfaceVariant)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(label, color = colors.onSurfaceVariant, maxLines = 1)
                    input()
                }
            }
        },
    )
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
