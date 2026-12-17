package com.flight.traffic.feature.transfer

import com.flight.traffic.domain.model.routeDisplayName
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.flight.traffic.feature.detail.TimelineRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flight.traffic.feature.navigation.LocalOnlineFavorites
import com.flight.traffic.BuildConfig
import com.flight.traffic.ui.SecondaryContentPadding
import com.flight.traffic.ui.TrafficHeader

@Composable
internal fun TransferPlansScreen(
    plans: List<TransitPlan>,
    onBack: () -> Unit,
    onMap: (TransitPlan) -> Unit,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val plan = plans.getOrNull(selected) ?: plans.first()
    val hasMap = BuildConfig.HAS_MAP_KEY && plan.segments.firstOrNull()?.points?.isNotEmpty() == true
    val favorites = LocalOnlineFavorites.current
    val state = favorites?.state?.collectAsStateWithLifecycle()?.value
    val saved = state?.plans?.any { it.itinerary == plan.itinerary } == true
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader("换乘方案", onBack, "返回换乘") {
            Surface(
                Modifier.padding(end = 8.dp).size(80.dp, 40.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row {
                    IconToggleButton(
                        checked = saved,
                        onCheckedChange = { favorites?.setPlan(plan, it) },
                        enabled = state?.busy == false,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            painterResource(if (saved) R.drawable.ic_favorite_selected else R.drawable.ic_favorite),
                            if (saved) "取消收藏方案" else "收藏方案",
                            Modifier.scale(16f / 19.8f),
                        )
                    }
                    IconButton({ onMap(plan) }, Modifier.size(40.dp), enabled = hasMap) {
                        Icon(painterResource(R.drawable.ic_map), "查看换乘地图", Modifier.scale(16f / 19.8f))
                    }
                }
            }
        }
        Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(SecondaryContentPadding)) {
            if (plans.size > 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    plans.indices.forEach { index ->
                        FilterChip(
                            selected = index == selected,
                            onClick = { selected = index },
                            label = { Text(stringResource(R.string.plan_number, index + 1)) },
                        )
                    }
                }
            }
            key(selected) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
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
                    if (!hasMap) CardNote(if (BuildConfig.HAS_MAP_KEY) "高德未返回可用轨迹" else "当前版本不支持地图")
                    if (state?.failed == true) CardNote("收藏操作失败，请重试", MaterialTheme.colorScheme.error)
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
