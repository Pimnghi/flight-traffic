package com.flight.traffic.feature.home

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                CityBanner(state.city)
                Spacer(Modifier.height(20.dp))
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val hint = if (state.mode == SearchMode.ROUTE) R.string.route_hint else R.string.stop_hint
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(stringResource(hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit() }),
                    )
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = submit,
                        enabled = state.canSearch,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.search)) }
                }
            }
            Surface(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    EmptySection(R.string.nearby, R.string.nearby_empty)
                    HorizontalDivider()
                    EmptySection(R.string.favorites, R.string.favorites_empty)
                    HorizontalDivider()
                    EmptySection(R.string.recent, R.string.recent_empty)
                }
            }
        }
    }
}

@Composable
private fun EmptySection(@StringRes title: Int, @StringRes description: Int) {
    Column(Modifier.padding(vertical = 20.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CityBanner(city: String) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF005B61), RoundedCornerShape(24.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(start = 20.dp, top = 24.dp, bottom = 24.dp)) {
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
