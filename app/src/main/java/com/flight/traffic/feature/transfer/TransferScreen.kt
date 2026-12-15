package com.flight.traffic.feature.transfer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.flight.traffic.domain.model.duplicateNames
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.flight.traffic.ui.TransitLabel
import com.flight.traffic.domain.repository.TransitPlan
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flight.traffic.R

@Composable
internal fun TransferScreen(
    model: TransferViewModel,
    demo: Boolean,
    position: @Composable () -> Unit = {},
    routeMap: @Composable (TransitPlan) -> Unit = {},
) {
    val state by model.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(stringResource(R.string.transfer_title), style = MaterialTheme.typography.headlineLarge)
                Text(
                    if (model.available) "珠海市 · 高德公交规划" else stringResource(if (demo) R.string.demo_notice else R.string.cache_notice),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            item {
                Surface(shape = MaterialTheme.shapes.large) {
                    Column(Modifier.padding(16.dp)) {
                        EndpointRow(R.string.origin, state.start?.name, R.string.select_start) {
                            model.pick(Endpoint.START)
                        }
                        position()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HorizontalDivider(Modifier.weight(1f))
                            TextButton(onClick = model::swap, enabled = state.start != null || state.end != null) {
                                Icon(painterResource(R.drawable.ic_transfer), null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.swap_stops))
                            }
                        }
                        EndpointRow(R.string.destination, state.end?.name, R.string.select_end) {
                            model.pick(Endpoint.END)
                        }
                        if (state.sameStop) Text(stringResource(R.string.same_stop), color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = model::plan,
                            enabled = model.available && state.valid && !state.loading,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.plan_trip)) }
                    }
                }
            }
            if (!model.available) item {
                Text(stringResource(R.string.transfer_note), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.plan_hint), style = MaterialTheme.typography.bodyMedium)
            }
            if (state.picking == null) {
                if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (state.failed) item { Text(stringResource(R.string.plan_failed) + state.errorCode.suffix()) }
                if (state.plans?.isEmpty() == true) item { Text(stringResource(R.string.plan_none)) }
                val plans = state.plans.orEmpty()
                if (plans.isNotEmpty()) item {
                    Text("共 ${plans.size} 个方案 · 时间为行程估算", Modifier.testTag("planCount"),
                        style = MaterialTheme.typography.bodyMedium)
                }
                itemsIndexed(plans) { index, plan ->
                    Surface(shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TransitLabel(R.drawable.ic_transfer, stringResource(R.string.plan_number, index + 1)) {
                                Text(
                                    stringResource(R.string.plan_metrics, plan.minutes, plan.transfers, plan.walkingMeters),
                                    Modifier.testTag("planMetrics"),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            plan.legs.forEach {
                                Text(stringResource(R.string.plan_leg, it.line, it.board, it.alight), Modifier.testTag("planLeg"))
                            }
                            routeMap(plan)
                        }
                    }
                }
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
                            if (model.available) model.search()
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
        },
        confirmButton = { TextButton(onClick = { model.choose(null) }) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun Int?.suffix() = this?.let { "（高德错误码 $it）" }.orEmpty()

@Composable
private fun EndpointRow(label: Int, name: String?, hint: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(name ?: stringResource(hint), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text("›")
    }
}
