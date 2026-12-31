package com.flight.traffic.feature.home

import com.flight.traffic.domain.repository.NearbyStatus
import com.flight.traffic.feature.settings.LinkRow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.flight.traffic.ui.GlassHost
import com.flight.traffic.ui.glassBackdrop
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.flight.traffic.BuildConfig
import com.flight.traffic.R
import com.flight.traffic.ui.ActionSize
import com.flight.traffic.ui.PageTitle
import com.flight.traffic.ui.glassSurface
import com.flight.traffic.ui.illustration.ZhuhaiGrandTheatreIllustration
import androidx.compose.runtime.CompositionLocalProvider

@Composable
internal fun HomeScreen(
    city: String,
    onCity: () -> Unit,
    onMap: () -> Unit,
    onTransfer: () -> Unit,
    demo: Boolean,
    nearby: NearbyStatus,
    onNearby: () -> Unit,
    onSearch: () -> Unit,
) = GlassHost {
    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val bannerHeight = maxHeight * 2 / 3
        val mapButtonWidth = maxWidth / 3
        val windowHeight = LocalWindowInfo.current.containerSize.height
        val background = MaterialTheme.colorScheme.background
        val section = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp)
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(bannerHeight).glassBackdrop(), contentAlignment = Alignment.TopCenter) {
                ZhuhaiGrandTheatreIllustration(modifier = Modifier.matchParentSize())
                Spacer(
                    Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.36f)
                        .background(
                            Brush.verticalGradient(
                                0f to background.copy(alpha = 0f),
                                0.25f to background.copy(alpha = 0.15f),
                                0.75f to background.copy(alpha = 0.85f),
                                1f to background,
                            ),
                        ),
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Layout(modifier = Modifier.fillMaxWidth(), content = {
                    Box(
                        Modifier.fillMaxWidth().background(
                            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent)),
                        ).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                            .padding(top = 16.dp, bottom = 32.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides Color.White) {
                            PageTitle(R.string.home, section)
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = city,
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 48.sp, lineHeight = 56.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.width(mapButtonWidth).homeGlassButton(onMap),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(painterResource(R.drawable.ic_map), null, Modifier.size(20.dp), MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    stringResource(R.string.city_map_action),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                            Box(
                                modifier = Modifier.width(ActionSize).homeGlassButton(onCity),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_city),
                                    stringResource(R.string.switch_city),
                                    Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }) { children, constraints ->
                    val header = children[0].measure(constraints)
                    val group = children[1].measure(constraints.copy(minWidth = 0))
                    // Center in the full window, avoiding title overlap on short screens.
                    val top = ((windowHeight - group.height) / 2).coerceAtLeast(header.height)
                    layout(constraints.maxWidth, top + group.height) {
                        header.placeRelative(0, 0)
                        group.placeRelative((constraints.maxWidth - group.width) / 2, top)
                    }
                }
                Surface(modifier = section, shape = MaterialTheme.shapes.large) {
                    LinkRow(R.string.search_title, R.drawable.ic_search, onOpen = onSearch)
                }
                val station = (nearby as? NearbyStatus.Ready)?.stops?.firstOrNull()?.stop
                Surface(modifier = section, shape = MaterialTheme.shapes.large) {
                    LinkRow(
                        label = R.string.nearby,
                        icon = R.drawable.ic_bus_stop,
                        summary = station?.let { if (demo) stringResource(R.string.nearby_demo, it.name) else it.name },
                        onOpen = onNearby,
                    )
                }
                Surface(modifier = section, shape = MaterialTheme.shapes.large) {
                    LinkRow(R.string.transfer_title, R.drawable.ic_trip_plan, onOpen = onTransfer)
                }
            }
        }
    }
}

@Composable
private fun Modifier.homeGlassButton(onClick: () -> Unit) = height(ActionSize)
    .clip(CircleShape)
    .glassSurface(nonLinear = true)
    .clickable(role = Role.Button, onClick = onClick)

@Composable
internal fun QueryField(
    state: HomeUiState,
    demo: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val hint = if (state.mode == SearchMode.ROUTE) R.string.route_hint else R.string.stop_hint
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        com.flight.traffic.ui.BottomSearchField(
            query = state.query,
            label = stringResource(hint),
            modifier = Modifier.focusRequester(fieldFocus),
            onSearch = { if (state.canSearch) onSearch() },
            trailing = {
                if (state.query.isNotEmpty()) {
                    val label = stringResource(R.string.clear_query)
                    IconButton(
                        onClick = {
                            onQueryChange("")
                            fieldFocus.requestFocus()
                            keyboard?.show()
                        },
                        modifier = Modifier.size(ActionSize).semantics { contentDescription = label },
                    ) { Text("×", style = MaterialTheme.typography.titleLarge) }
                }
            },
            onChange = onQueryChange,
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
