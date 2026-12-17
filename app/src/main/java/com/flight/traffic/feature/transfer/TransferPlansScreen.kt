package com.flight.traffic.feature.transfer

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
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
                        Column(Modifier.fillMaxWidth().padding(SettingsTextInset)) {
                            val atBoard = !plan.legs.first().walkBefore && plan.origin == plan.legs.first().board
                            val atAlight = !plan.walkAfter && plan.destination == plan.legs.last().alight
                            if (!atBoard) StationNode(plan.origin, "起点", first = true)
                            plan.legs.forEachIndexed { index, leg ->
                                if (leg.walkBefore) WalkingLink()
                                val first = index == 0 && atBoard
                                val last = index == plan.legs.lastIndex && atAlight
                                StationNode(leg.board, if (first) "起点 · 上车" else "上车", first = first, line = leg.line)
                                StationNode(leg.alight, if (last) "下车 · 终点" else "下车", last = last, alight = true)
                            }
                            if (plan.walkAfter) WalkingLink()
                            if (!atAlight) StationNode(plan.destination, "终点", last = true)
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
private fun WalkingLink() {
    val colors = MaterialTheme.colorScheme
    Text(
        "步行",
        Modifier.fillMaxWidth().drawBehind {
            val x = 10.dp.toPx()
            drawLine(colors.outline, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
        }.padding(start = 32.dp, top = 4.dp, bottom = 4.dp),
        textAlign = TextAlign.End,
        color = colors.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun StationNode(
    station: String,
    action: String,
    first: Boolean = false,
    last: Boolean = false,
    line: String? = null,
    alight: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val boarding = line != null
    // Draw each half of the connection inside its row so wrapped labels stay aligned.
    Row(
        Modifier.fillMaxWidth().drawBehind {
            val x = 10.dp.toPx()
            val node = Offset(x, size.height / 2)
            fun connect(y: Float, riding: Boolean) {
                drawLine(
                    if (riding) colors.primary else colors.outline,
                    node, Offset(x, y),
                    strokeWidth = if (riding) 3.dp.toPx() else 2.dp.toPx(),
                    pathEffect = if (riding) null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
            }
            if (!first) connect(0f, alight)
            if (!last) connect(size.height, boarding)
            drawCircle(colors.primary, 6.dp.toPx(), node)
            if (!first && !last) drawCircle(colors.surface, 3.dp.toPx(), node)
        }.padding(start = 32.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(station, style = MaterialTheme.typography.titleMedium)
            if (line != null) {
                Text(line, Modifier.testTag("planLeg"), color = colors.primary, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(
            action,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }
}
