package com.flight.traffic.feature.home

import com.flight.traffic.domain.repository.NearbyStatus
import com.flight.traffic.feature.settings.LinkRow
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.flight.traffic.BuildConfig
import com.flight.traffic.R
import com.flight.traffic.ui.PageTitle

@Composable
fun HomeScreen(city: String, onCity: () -> Unit, onMap: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CityBanner(city, onCity, onMap)
        Spacer(Modifier.height(24.dp))
        Text(
            stringResource(R.string.home_intro),
            modifier = Modifier.widthIn(max = 480.dp).padding(horizontal = 12.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun TravelScreen(
    onTransfer: () -> Unit,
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
            LinkRow(R.string.search_title, R.drawable.ic_search, onOpen = onSearch)
        }
        val station = (nearby as? NearbyStatus.Ready)?.stops?.firstOrNull()?.stop
        Surface(modifier = section, shape = MaterialTheme.shapes.large) {
            LinkRow(
                label = R.string.nearby,
                icon = R.drawable.ic_pin,
                summary = station?.let { if (demo) stringResource(R.string.nearby_demo, it.name) else it.name },
                onOpen = onNearby,
            )
        }
        Surface(modifier = section, shape = MaterialTheme.shapes.large) {
            LinkRow(R.string.transfer_title, R.drawable.ic_transfer, onOpen = onTransfer)
        }
    }
}

@Composable
private fun CityBanner(city: String, onCity: () -> Unit, onMap: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.widthIn(max = 568.dp).fillMaxWidth().height(IntrinsicSize.Min)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.horizontalGradient(listOf(colors.primary, colors.secondary))),
    ) {
        Box(
            Modifier.weight(1f).fillMaxHeight()
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.settings_city), onClick = onCity)
                .padding(horizontal = 12.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(city, color = colors.onPrimary, style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        Box(
            Modifier.weight(1.1f).fillMaxHeight().heightIn(min = 168.dp)
                .clickable(role = Role.Button, onClick = onMap)
                .padding(end = 20.dp, start = 4.dp, top = 16.dp, bottom = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_zhuhai_outline),
                contentDescription = stringResource(R.string.city_map_action),
                modifier = Modifier.widthIn(max = 184.dp).fillMaxWidth().aspectRatio(1.4f),
                tint = colors.onSecondary,
            )
        }
    }
}

@Composable
internal fun QueryField(
    state: HomeUiState,
    demo: Boolean,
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
    val hint = if (state.mode == SearchMode.ROUTE) R.string.route_hint else R.string.stop_hint
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus),
            placeholder = { Text(stringResource(hint)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, Modifier.size(20.dp)) },
            singleLine = true,
            shape = androidx.compose.foundation.shape.CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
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
        if (demo || !BuildConfig.WITH_AMAP) {
            Text(
                stringResource(if (demo) R.string.demo_notice else R.string.cache_notice),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
