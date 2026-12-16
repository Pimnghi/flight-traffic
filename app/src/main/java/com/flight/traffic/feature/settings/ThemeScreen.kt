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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
private const val PALETTE_COLUMNS = 4
// A null color selects the system palette, just as in SettingsRepository.
private val paletteRows = (listOf<Preset?>(null) + palettes).chunked(PALETTE_COLUMNS)

@Composable
internal fun ColorSelector(values: AppSettings, onSelect: (Int?) -> Unit) {
    val systemLabel = stringResource(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) R.string.dynamic_color else R.string.color_default,
    )
    val selectedColor = if (values.dynamicColor) null else values.presetColor
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        paletteRows.forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { preset ->
                    val selected = selectedColor == preset?.argb
                    val colors = trafficColors(dark, dynamic = preset == null, presetColor = preset?.argb)
                    Column(
                        Modifier.weight(1f).selectable(selected, role = Role.RadioButton) {
                            onSelect(preset?.argb)
                        }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PalettePreview(
                            colors, selected,
                            modifier = Modifier.widthIn(max = 68.dp).fillMaxWidth(0.88f).aspectRatio(1f),
                            dynamic = preset == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                        )
                        Text(
                            preset?.name ?: systemLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                repeat(PALETTE_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PalettePreview(colors: ColorScheme, selected: Boolean, modifier: Modifier, dynamic: Boolean) {
    val tile = lerp(colors.background, colors.primary, 0.1f)
    Box(modifier.background(tile, RoundedCornerShape(22)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize(0.76f)) {
            drawArc(colors.primary, 180f, 180f, useCenter = true)
            drawArc(colors.tertiary, 90f, 90f, useCenter = true)
            drawArc(colors.primaryContainer, 0f, 90f, useCenter = true)
        }
        AnimatedVisibility(selected, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            Canvas(Modifier.fillMaxSize(0.44f)) {
                drawCircle(colors.background)
                val bend = Offset(size.width * .44f, size.height * .62f)
                val stroke = size.width * .075f
                drawLine(colors.primary, Offset(size.width * .3f, center.y), bend, stroke, StrokeCap.Round)
                drawLine(colors.primary, bend, Offset(size.width * .71f, size.height * .36f), stroke, StrokeCap.Round)
            }
        }
        if (dynamic) {
            Icon(
                painter = painterResource(R.drawable.ic_eyedropper),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.align(Alignment.BottomEnd).fillMaxSize(0.38f)
                    .background(colors.background, CircleShape).padding(2.dp),
            )
        }
    }
}
