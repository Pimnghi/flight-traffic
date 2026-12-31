package com.flight.traffic.feature.transfer

import com.flight.traffic.domain.model.routeDisplayName
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.flight.traffic.ui.ActionSize
import com.flight.traffic.ui.secondaryScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import com.flight.traffic.feature.detail.TimelineRow
import com.flight.traffic.feature.detail.DetailFavorite
import com.flight.traffic.feature.detail.DetailPage
import com.flight.traffic.feature.detail.MapSheetLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.domain.repository.TransitPlan
import com.flight.traffic.feature.settings.CardNote
import com.flight.traffic.feature.settings.SettingValueRow
import com.flight.traffic.feature.settings.SettingsGroupGap
import com.flight.traffic.feature.settings.SettingsTextInset
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flight.traffic.feature.navigation.LocalOnlineFavorites
import com.flight.traffic.BuildConfig
import com.flight.traffic.ui.TrafficHeader

@Composable
internal fun TransferPlansScreen(
    plans: List<TransitPlan>,
    onBack: () -> Unit,
    mapContent: @Composable (TransitPlan) -> Unit = { TransferMap(it) },
) {
    val pager = rememberPagerState { plans.size }
    val scope = rememberCoroutineScope()
    val selected = pager.currentPage
    val plan = plans.getOrNull(selected) ?: plans.first()
    val hasMap = plan.hasMap()
    val favorites = LocalOnlineFavorites.current
    val state = favorites?.state?.collectAsStateWithLifecycle()?.value
    val saved = state?.plans?.any { it.itinerary == plan.itinerary } == true
    MapSheetLayout(hasMap, onBack, { key(plan) { mapContent(plan) } }, "收起方案地图") { openMap, back, headerModifier, _ ->
        DetailPage(
            mapLabel = stringResource(R.string.view_plan_map),
            mapEnabled = hasMap,
            onMap = openMap,
            header = {
                Box(headerModifier) {
                    TrafficHeader(stringResource(R.string.plans_title), back, stringResource(R.string.back_to_planning)) {
                        DetailFavorite(
                            saved = saved,
                            favoriteEnabled = state?.busy == false,
                            label = if (saved) "取消收藏方案" else "收藏方案",
                            onFavorite = { favorites?.setPlan(plan, !saved) },
                        )
                    }
                }
            },
        ) { listPadding ->
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
                if (plans.size > 1) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        plans.indices.forEach { index ->
                            val requester = remember { BringIntoViewRequester() }
                            if (index == selected) LaunchedEffect(requester) { requester.bringIntoView() }
                            FilterChip(
                                modifier = Modifier.height(ActionSize).bringIntoViewRequester(requester),
                                selected = index == selected,
                                onClick = { scope.launch { pager.animateScrollToPage(index) } },
                                label = { Text(stringResource(R.string.plan_number, index + 1)) },
                            )
                        }
                    }
                }
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize().testTag("planPager"),
                    pageSpacing = 16.dp,
                    verticalAlignment = Alignment.Top,
                    userScrollEnabled = plans.size > 1,
                ) { page ->
                    val plan = plans[page]
                    val bottom = listPadding.calculateBottomPadding()
                    Column(Modifier.testTag("planPage$page").secondaryScroll(underHeader = plans.size == 1).padding(bottom = bottom)) {
                        Surface(shape = MaterialTheme.shapes.large) {
                            Column(Modifier.testTag("planMetrics").semantics(mergeDescendants = true) {}) {
                                SettingValueRow("预计时间", "${plan.minutes} 分钟")
                                HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                                SettingValueRow("换乘次数", "${plan.transfers} 次")
                                HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                                SettingValueRow("步行距离", "${plan.walkingMeters} 米")
                            }
                        }
                        Spacer(Modifier.height(SettingsGroupGap))
                        Surface(shape = MaterialTheme.shapes.large) {
                            Column(Modifier.fillMaxWidth()) {
                                val atBoard = !plan.legs.first().walkBefore && plan.origin == plan.legs.first().board
                                val atAlight = !plan.walkAfter && plan.destination == plan.legs.last().alight
                                if (!atBoard) StationNode(plan.origin, "起点", first = true, walkAfter = plan.legs.first().walkBefore)
                                plan.legs.forEachIndexed { index, leg ->
                                    if (leg.walkBefore) StationNode(null, "步行")
                                    val first = index == 0 && atBoard
                                    val last = index == plan.legs.lastIndex && atAlight
                                    StationNode(
                                        leg.board, if (first) "起点 · 上车" else "上车",
                                        first = first, line = leg.line, rideStop = true,
                                        walkBefore = leg.walkBefore,
                                    )
                                    StationNode(
                                        leg.alight, if (last) "下车 · 终点" else "下车",
                                        last = last, rideStop = true,
                                        walkAfter = plan.legs.getOrNull(index + 1)?.walkBefore ?: plan.walkAfter,
                                    )
                                }
                                if (plan.walkAfter) StationNode(null, "步行")
                                if (!atAlight) StationNode(plan.destination, "终点", last = true, walkBefore = plan.walkAfter)
                            }
                        }
                        if (!plan.hasMap()) CardNote(if (BuildConfig.HAS_MAP_KEY) "高德未返回可用轨迹" else "当前版本不支持地图")
                        if (state?.failed == true) CardNote("收藏操作失败，请重试", MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun StationNode(
    station: String?,
    action: String,
    first: Boolean = false,
    last: Boolean = false,
    line: String? = null,
    rideStop: Boolean = false,
    walkBefore: Boolean = false,
    walkAfter: Boolean = false,
) {
    TimelineRow(
        first = first,
        last = last,
        insets = PaddingValues(horizontal = SettingsTextInset),
        showNode = station != null,
        filled = rideStop,
        dashedBefore = station == null || walkBefore,
        dashedAfter = station == null || walkAfter,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            if (station != null) Text(station, style = MaterialTheme.typography.titleMedium)
            if (line != null) {
                Text(
                    line.routeDisplayName(), Modifier.testTag("planLeg"),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Text(
            action,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun TransitPlan.hasMap() = BuildConfig.HAS_MAP_KEY && segments.firstOrNull()?.points?.isNotEmpty() == true
