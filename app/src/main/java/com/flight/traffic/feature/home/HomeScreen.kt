package com.flight.traffic.feature.home

import com.flight.traffic.domain.repository.NearbyStatus
import com.flight.traffic.feature.nearby.NearbyMessage
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.flight.traffic.BuildConfig
import com.flight.traffic.R
import com.flight.traffic.ui.PageTitle
import com.flight.traffic.ui.MenuChevron

@Composable
fun HomeScreen(city: String, nearby: NearbyStatus) {
    var showMap by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PageTitle(R.string.home_title, Modifier.widthIn(max = 600.dp))
        Column(
            Modifier.weight(1f).widthIn(max = 576.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CityBanner(city, nearby as? NearbyStatus.Ready) { showMap = true }
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.home_intro),
                modifier = Modifier.widthIn(max = 480.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (showMap) CityMapEntry { showMap = false }
}

@Composable
internal fun TravelScreen(
    transfer: @Composable () -> Unit,
    demo: Boolean,
    nearby: NearbyStatus,
    onNearby: () -> Unit,
    onSearch: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val section = Modifier.widthIn(max = 600.dp).fillMaxWidth()
        PageTitle(R.string.travel, section)
        Surface(modifier = section, shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onSearch).padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_search), null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.search_title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    MenuChevron(Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider()
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onNearby).padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_pin), null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.nearby), style = MaterialTheme.typography.titleMedium)
                        if (nearby is NearbyStatus.Ready && nearby.stops.isNotEmpty()) {
                            if (nearby.center == null && demo) Text(stringResource(R.string.nearby_demo), style = MaterialTheme.typography.bodySmall)
                            val first = nearby.stops.first()
                            Text(
                                first.stop.name + " · " + stringResource(R.string.nearby_distance, first.meters),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else NearbyMessage(nearby)
                    }
                    Text(stringResource(R.string.nearby_all), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Box(section) { transfer() }
    }
}

@Composable
private fun CityBanner(city: String, nearby: NearbyStatus.Ready?, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.onPrimary
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(
            Brush.linearGradient(listOf(colors.primary, colors.secondary)),
        ).clickable(onClickLabel = stringResource(R.string.city_map_action), role = Role.Button, onClick = open)
            .padding(vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(start = 20.dp, top = 18.dp, bottom = 18.dp)) {
            Text(stringResource(R.string.app_name), color = ink.copy(alpha = 0.9f), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            Text(city, color = ink, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            val location = when {
                nearby?.center == null -> stringResource(R.string.location_off)
                nearby.mock -> "上次定位 · 模拟位置"
                nearby.approximate -> "上次定位 · 大致位置"
                else -> "上次定位 · 精确定位已授权"
            }
            Text(location, color = ink, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(18.dp), tint = ink.copy(alpha = 0.9f))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.city_map_hint), color = ink, style = MaterialTheme.typography.labelLarge)
            }
        }
        val compact = LocalDensity.current.fontScale > 1.25f
        Canvas(Modifier.weight(if (compact) 0.5f else 0.88f).height(134.dp)) {
            fun point(x: Float, y: Float) = Offset(size.width * x, size.height * y)
            val accent = ink.copy(alpha = 0.65f)
            drawCircle(colors.tertiaryContainer, size.minDimension * .16f, point(.73f, .28f))
            for (tower in listOf(.28f, .6f)) {
                for (step in 1..3) {
                    for (side in listOf(-1, 1)) {
                        drawLine(accent, point(tower, .24f), point(tower + side * step * .055f, .7f), 1.dp.toPx())
                    }
                }
                drawLine(ink, point(tower, .18f), point(tower, .82f), 3.dp.toPx(), StrokeCap.Round)
            }
            drawLine(ink, point(.02f, .7f), point(1f, .7f), 3.dp.toPx())
            drawLine(accent, point(.14f, .84f), point(.85f, .84f), 2.dp.toPx(), StrokeCap.Round)
            drawLine(accent, point(.38f, .94f), point(.69f, .94f), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
internal fun QueryCard(
    state: HomeUiState,
    demo: Boolean,
    onModeChange: (SearchMode) -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val submit = {
        if (state.canSearch) {
            focus.clearFocus()
            onSearch()
        }
    }
    Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.search_label), style = MaterialTheme.typography.titleMedium)
            if (demo || !BuildConfig.WITH_AMAP) {
                Text(
                    stringResource(if (demo) R.string.demo_notice else R.string.cache_notice),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val count = SearchMode.entries.size
                SearchMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = state.mode == mode,
                        onClick = { onModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, count),
                    ) {
                        Text(stringResource(if (mode == SearchMode.ROUTE) R.string.routes else R.string.stops))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stack = maxWidth < 290.dp * LocalDensity.current.fontScale
                val hint = if (state.mode == SearchMode.ROUTE) R.string.route_hint else R.string.stop_hint
                val field: @Composable (Modifier) -> Unit = { modifier ->
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        modifier = modifier.focusRequester(fieldFocus),
                        label = { Text(stringResource(hint)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        trailingIcon = if (state.query.isEmpty()) null else {
                            {
                                val label = stringResource(R.string.clear_query)
                                IconButton(
                                    onClick = {
                                        onQueryChange("")
                                        fieldFocus.requestFocus()
                                        keyboard?.show()
                                    },
                                    modifier = Modifier.semantics { contentDescription = label },
                                ) { Text("×", style = MaterialTheme.typography.titleLarge) }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit() }),
                    )
                }
                val button: @Composable (Modifier) -> Unit = { modifier ->
                    Button(
                        onClick = submit,
                        enabled = state.canSearch,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        shape = MaterialTheme.shapes.medium,
                        modifier = modifier.heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.search)) }
                }
                if (stack) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        field(Modifier.fillMaxWidth())
                        button(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        field(Modifier.weight(1f))
                        button(Modifier)
                    }
                }
            }
        }
    }
}
