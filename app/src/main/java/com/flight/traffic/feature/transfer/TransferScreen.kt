package com.flight.traffic.feature.transfer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.flight.traffic.feature.settings.SettingsGroup
import com.flight.traffic.feature.settings.CardNote
import com.flight.traffic.feature.settings.SettingsGroupGap
import com.flight.traffic.feature.settings.SettingsTextInset
import com.flight.traffic.ui.HeaderIconButton
import com.flight.traffic.ui.SecondaryContentPadding
import com.flight.traffic.ui.TrafficHeader
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.flight.traffic.domain.model.duplicateNames
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.flight.traffic.ui.MenuChevron
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flight.traffic.R

@Composable
internal fun TransferScreen(
    model: TransferViewModel,
    demo: Boolean,
    onBack: () -> Unit,
    position: @Composable () -> Unit = {},
) {
    val state by model.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader(stringResource(R.string.transfer_title), onBack) {
            Box(Modifier.padding(end = 4.dp)) {
                HeaderIconButton(
                    R.drawable.ic_transfer, stringResource(R.string.swap_stops), model::swap,
                    enabled = state.start != null || state.end != null,
                )
            }
        }
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(SecondaryContentPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
        ) {
            EndpointRow(R.string.origin, state.start?.name, R.string.select_start) {
                model.pick(Endpoint.START)
            }
            Column {
                EndpointRow(R.string.destination, state.end?.name, R.string.select_end) {
                    model.pick(Endpoint.END)
                }
                if (state.sameStop) CardNote(stringResource(R.string.same_stop), MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = model::plan,
                enabled = model.available && state.valid && !state.loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.plan_trip)) }
            if (!model.available) {
                Text(stringResource(if (demo) R.string.demo_notice else R.string.cache_notice),
                    color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.transfer_note), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.plan_hint), style = MaterialTheme.typography.bodyMedium)
            }
            if (state.picking == null) {
                if (state.loading) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (state.failed) { Text(stringResource(R.string.plan_failed) + state.errorCode.suffix()) }
                if (state.plans?.isEmpty() == true) { Text(stringResource(R.string.plan_none)) }
            }
        }
    }
    val picking = state.picking ?: return
    val duplicates = remember(state.matches) { state.matches.duplicateNames() }
    AlertDialog(
        onDismissRequest = { model.choose(null) },
        title = { Text(stringResource(if (picking == Endpoint.START) R.string.select_start else R.string.select_end)) },
        text = {
            val focus = LocalFocusManager.current
            Column {
                position()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = model::filter,
                            label = { Text(stringResource(R.string.stop_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                focus.clearFocus()
                                if (model.available && state.query.isNotBlank() && !state.loading) model.search()
                            }),
                        )
                        if (model.available) {
                            TextButton(onClick = { focus.clearFocus(); model.search() },
                                enabled = state.query.isNotBlank() && !state.loading) { Text("搜索珠海站点") }
                        } else Text(stringResource(if (demo) R.string.demo_notice else R.string.pick_hint))
                    }
                    items(state.matches) { stop ->
                        Column(Modifier.fillMaxWidth().testTag("transferChoice").clickable { model.choose(stop) }.padding(vertical = 10.dp)) {
                            Text(stop.name, style = MaterialTheme.typography.titleMedium)
                            if (model.available && stop.name in duplicates) Text(stringResource(R.string.duplicate_station, stop.key.id))
                            if (model.available) Text(stringResource(R.string.coordinates, stop.latitude!!, stop.longitude!!))
                            else if (!demo) Text(stringResource(R.string.stop_id, stop.key.id))
                        }
                    }
                    when {
                        state.loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                        state.failed -> item {
                            Text(stringResource(R.string.search_failed) + state.errorCode.suffix(), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = if (state.hasMore) model::loadMore else model::search) {
                                Text(stringResource(R.string.reload))
                            }
                        }
                        state.hasMore -> item {
                            TextButton(onClick = model::loadMore) { Text(stringResource(R.string.more_stations)) }
                        }
                        state.searched && state.matches.isEmpty() -> item { Text(stringResource(R.string.no_results)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { model.choose(null) }) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun Int?.suffix() = this?.let { "（高德错误码 $it）" }.orEmpty()

@Composable
private fun EndpointRow(label: Int, name: String?, hint: Int, onClick: () -> Unit) {
    SettingsGroup(label) {
        Surface(onClick = onClick, shape = MaterialTheme.shapes.large) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = SettingsTextInset, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(name ?: stringResource(hint), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                MenuChevron(Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
