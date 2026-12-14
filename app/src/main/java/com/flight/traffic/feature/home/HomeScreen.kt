package com.flight.traffic.feature.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.flight.traffic.R

@Composable
fun HomeScreen(
    state: HomeUiState,
    onModeChange: (SearchMode) -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val submit = {
        if (state.canSearch) {
            focus.clearFocus()
            onSearch()
        }
    }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val section = Modifier.widthIn(max = 600.dp).fillMaxWidth()
        Box(section) { CityBanner(state.city) }
        Surface(modifier = section, shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.search_label), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SearchMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = state.mode == mode,
                            onClick = { onModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, SearchMode.entries.size),
                        ) {
                            Text(stringResource(if (mode == SearchMode.ROUTE) R.string.routes else R.string.stops))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    val hint = if (state.mode == SearchMode.ROUTE) R.string.route_hint else R.string.stop_hint
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(hint), maxLines = 1) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit() }),
                    )
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = submit,
                        enabled = state.canSearch,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.search)) }
                }
            }
        }
        Surface(modifier = section, shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                EmptySection(R.drawable.ic_pin, R.string.nearby, R.string.nearby_empty)
                HorizontalDivider()
                EmptySection(R.drawable.ic_favorite, R.string.favorites, R.string.favorites_empty)
                HorizontalDivider()
                EmptySection(R.drawable.ic_history, R.string.recent, R.string.recent_empty)
            }
        }
    }
}

@Composable
private fun EmptySection(@DrawableRes icon: Int, @StringRes title: Int, @StringRes description: Int) {
    Row(
        Modifier.padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Icon(painterResource(icon), null, Modifier.padding(10.dp))
        }
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CityBanner(city: String) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF005B61), MaterialTheme.shapes.large),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(start = 20.dp, top = 18.dp, bottom = 18.dp)) {
            Text(stringResource(R.string.app_name), color = Color(0xFFACEEE2), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            Text(city, color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.location_off), color = Color.White, style = MaterialTheme.typography.bodySmall)
        }
        Canvas(Modifier.weight(1f).height(108.dp)) {
            fun point(x: Float, y: Float) = Offset(size.width * x, size.height * y)
            val mint = Color(0xFF79DACE)
            drawCircle(Color(0xFFFFCF79), size.minDimension * .16f, point(.73f, .28f))
            for (tower in listOf(.28f, .6f)) {
                for (step in 1..3) {
                    for (side in listOf(-1, 1)) {
                        drawLine(mint, point(tower, .24f), point(tower + side * step * .055f, .7f), 1.dp.toPx())
                    }
                }
                drawLine(Color.White, point(tower, .18f), point(tower, .82f), 3.dp.toPx(), StrokeCap.Round)
            }
            drawLine(Color.White, point(.02f, .7f), point(1f, .7f), 3.dp.toPx())
            drawLine(mint, point(.14f, .84f), point(.85f, .84f), 2.dp.toPx(), StrokeCap.Round)
            drawLine(mint, point(.38f, .94f), point(.69f, .94f), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}
