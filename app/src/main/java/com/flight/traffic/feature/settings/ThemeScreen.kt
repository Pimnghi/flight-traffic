package com.flight.traffic.feature.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.domain.model.AppSettings
import com.flight.traffic.ui.theme.trafficColors

private class Preset(val name: String, rgb: Long) {
    val argb = rgb.toInt()
}

private val palettes = listOf(
    Preset("松绿", 0xFF00724A), Preset("粉红色", 0xFFC94373), Preset("红色", 0xFFE04836),
    Preset("橙色", 0xFFFF851B), Preset("琥珀色", 0xFFFFB300), Preset("黄色", 0xFFFFDE22),
    Preset("酸橙色", 0xFFBBC819), Preset("浅绿色", 0xFF8BC34A), Preset("绿色", 0xFF359447),
    Preset("青色", 0xFF009688), Preset("蓝绿色", 0xFF009DB5), Preset("浅蓝色", 0xFF039BE5),
    Preset("蓝色", 0xFF1976D2), Preset("靛蓝色", 0xFF495BB4), Preset("紫色", 0xFF9A47AC),
    Preset("深紫色", 0xFF6846AC), Preset("蓝灰色", 0xFF546E7A), Preset("棕色", 0xFF92533B),
    Preset("灰色", 0xFF747474),
)
private val colorSize = 32.dp
// A null color selects the system palette, just as in SettingsRepository.
private val colorOptions = listOf<Preset?>(null) + palettes

@Composable
internal fun ColorSelector(values: AppSettings, onSelect: (Int?) -> Unit) {
    val systemLabel = stringResource(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) R.string.dynamic_color else R.string.color_default,
    )
    val selectedColor = if (values.dynamicColor) null else values.presetColor
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Keep touch targets apart and align an incomplete row with the columns above.
        val columns = (1 + ((maxWidth - colorSize) / 48.dp).toInt()).coerceIn(1, 10)
        val paletteRows = remember(columns) { colorOptions.chunked(columns) }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            paletteRows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { preset ->
                        val colors = trafficColors(dark, dynamic = preset == null, presetColor = preset?.argb)
                        val selected = selectedColor == preset?.argb
                        ColorDot(
                            colors = colors,
                            label = preset?.name ?: systemLabel,
                            selected = selected,
                            dynamic = preset == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                            onClick = { onSelect(preset?.argb) },
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.size(colorSize)) }
                }
            }
        }
    }
}

@Composable
private fun ColorDot(
    colors: ColorScheme,
    label: String,
    selected: Boolean,
    dynamic: Boolean,
    onClick: () -> Unit,
) {
    Box {
        Box(
            Modifier.size(colorSize).clip(CircleShape).background(colors.primary)
                .semantics { contentDescription = label }
                .selectable(selected, role = Role.RadioButton, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(selected, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                Canvas(Modifier.size(18.dp)) {
                    val bend = Offset(size.width * .4f, size.height * .72f)
                    val stroke = 2.dp.toPx()
                    drawLine(colors.onPrimary, Offset(size.width * .15f, center.y), bend, stroke, StrokeCap.Round)
                    drawLine(colors.onPrimary, bend, Offset(size.width * .85f, size.height * .28f), stroke, StrokeCap.Round)
                }
            }
        }
        if (dynamic) {
            Icon(
                painter = painterResource(R.drawable.ic_eyedropper),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp)
                    .size(16.dp).background(MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp),
            )
        }
    }
}
