package com.flight.traffic.ui.illustration

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * A native Jetpack Compose drawing of Zhuhai Grand Theatre in a muted,
 * Material-inspired flat illustration style.
 *
 * Crop the portrait artwork around the shells, extending sky and sea on wide screens.
 */
@Composable
fun ZhuhaiGrandTheatreIllustration(
    modifier: Modifier = Modifier,
    description: String = "珠海大剧院的低饱和度极简矢量插画"
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val skyTop = if (dark) lerp(Color.Black, colors.primary, 0.36f) else colors.primary
    val horizon = if (dark) lerp(Color.Black, colors.primary, 0.78f) else lerp(colors.primary, Color.White, 0.68f)
    val palette = TheatrePalette(skyTop)
    Canvas(
        modifier = modifier
            .clipToBounds()
            .semantics { contentDescription = description }
    ) {
        if (size.isEmpty()) return@Canvas
        val factor = (size.width / ART_WIDTH).coerceIn(size.height / ART_HEIGHT, size.height / 1000f)
        val extra = (size.width / factor - ART_WIDTH).coerceAtLeast(0f) / 2
        val top = (860f - size.height / factor / 2).coerceIn(0f, (ART_HEIGHT - size.height / factor).coerceAtLeast(0f))
        withTransform({
            translate((size.width - ART_WIDTH * factor) / 2, -top * factor)
            scale(factor, factor, pivot = Offset.Zero)
        }) {
            drawSky(extra, skyTop, horizon)
            drawClouds()
            // Keep the shoreline above the city label across different banner proportions.
            val lift = (SHORE_BOTTOM - top - size.height / factor * 0.72f).coerceAtLeast(0f)
            translate(top = -lift) {
                drawSea(extra, lerp(skyTop, horizon, 0.68f), skyTop, ART_HEIGHT + lift)
                drawRearShellAndFrame(palette)
                drawMainRearShell(palette)
                drawFrontShell(palette)
                drawPodiumAndWaterfront(palette)
                drawShoreline(palette)
                drawWaterRipples()
            }
        }
    }
}

private const val ART_WIDTH = 1024f
private const val ART_HEIGHT = 1536f
private const val SHORE_BOTTOM = 1248f

// Retain the warm shell highlights while tinting the shaded surfaces with the sky.
private class TheatrePalette(sky: Color) {
    val deep = lerp(sky, Color.Black, 0.22f)
    val glass = lerp(sky, Color.White, 0.08f)
    val steel = lerp(sky, Color.White, 0.22f)
    val shade = lerp(sky, Color.White, 0.35f)
    val soft = lerp(sky, Color.White, 0.55f)
    val pearl = lerp(sky, Color.White, 0.82f)
}

private fun DrawScope.drawSky(extra: Float, skyTop: Color, horizon: Color) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(skyTop, lerp(skyTop, horizon, 0.36f), horizon),
            startY = 0f,
            endY = 1240f
        ),
        topLeft = Offset(-extra, 0f),
        size = Size(ART_WIDTH + extra * 2, 1240f)
    )
}

private fun DrawScope.drawClouds() {
    val leftCloud = Path().apply {
        moveTo(0f, 570f)
        lineTo(0f, 600f)
        cubicTo(42f, 553f, 105f, 553f, 132f, 614f)
        cubicTo(165f, 597f, 204f, 615f, 218f, 636f)
        lineTo(275f, 636f)
        cubicTo(294f, 636f, 301f, 647f, 278f, 648f)
        lineTo(0f, 648f)
        close()
    }
    drawPath(leftCloud, Color.White.copy(alpha = 0.14f))

    val rightCloud = Path().apply {
        moveTo(765f, 401f)
        cubicTo(794f, 401f, 807f, 390f, 819f, 376f)
        cubicTo(844f, 347f, 885f, 342f, 915f, 359f)
        cubicTo(941f, 319f, 984f, 309f, 1024f, 331f)
        lineTo(1024f, 415f)
        lineTo(777f, 415f)
        cubicTo(757f, 415f, 755f, 402f, 765f, 401f)
        close()
    }
    drawPath(rightCloud, Color.White.copy(alpha = 0.14f))

    val lowCloud = Path().apply {
        moveTo(0f, 1007f)
        cubicTo(20f, 986f, 44f, 980f, 72f, 989f)
        cubicTo(90f, 969f, 120f, 970f, 140f, 990f)
        lineTo(0f, 1014f)
        close()
    }
    drawPath(lowCloud, Color.White.copy(alpha = 0.10f))
    val farRightCloud = Path().apply {
        moveTo(964f, 1020f)
        cubicTo(986f, 990f, 1007f, 987f, 1024f, 1000f)
        lineTo(1024f, 1040f)
        lineTo(964f, 1040f)
        close()
    }
    drawPath(farRightCloud, Color.White.copy(alpha = 0.10f))
}

private fun DrawScope.drawSea(extra: Float, shore: Color, foreground: Color, bottom: Float) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(shore, foreground),
            startY = 1220f,
            endY = bottom
        ),
        topLeft = Offset(-extra, 1220f),
        size = Size(ART_WIDTH + extra * 2, bottom - 1220f)
    )
}

private fun DrawScope.drawRearShellAndFrame(palette: TheatrePalette) {
    val arch = Path().apply {
        moveTo(646f, 535f)
        cubicTo(842f, 493f, 1014f, 710f, 953f, 1145f)
        lineTo(810f, 1145f)
        close()
    }
    drawPath(arch, Brush.verticalGradient(listOf(palette.shade, palette.deep), 530f, 1145f))
    clipPath(arch) {
        val reveal = Path().apply {
            moveTo(816f, 753f)
            lineTo(884f, 863f)
            lineTo(874f, 922f)
            cubicTo(905f, 1008f, 915f, 1060f, 922f, 1145f)
            lineTo(811f, 1145f)
            close()
        }
        drawPath(reveal, Brush.verticalGradient(listOf(palette.deep, palette.soft), 860f, 1110f))
        clipPath(reveal) {
            for (y in 925..1130 step 18) {
                drawLine(palette.steel.copy(alpha = 0.13f), Offset(840f, y.toFloat()), Offset(925f, y + 3f), 1f)
            }
        }
    }

    // Sample both rails at matching curve parameters so the braces narrow with the arch.
    fun rail(t: Float, outside: Boolean): Offset {
        val u = 1f - t
        val a = u * u * u
        val b = 3f * u * u * t
        val c = 3f * u * t * t
        val d = t * t * t
        return if (outside) {
            Offset(646 * a + 842 * b + 1014 * c + 953 * d, 535 * a + 493 * b + 710 * c + 1145 * d)
        } else {
            Offset(685 * a + 842 * b + 981 * c + 939 * d, 600 * a + 601 * b + 788 * c + 1145 * d)
        }
    }
    val outer = Path()
    val inner = Path()
    val frame = Path()
    for (i in 0..96) {
        val p = rail(i / 96f, true)
        val q = rail(i / 96f, false)
        if (i == 0) {
            outer.moveTo(p.x, p.y)
            inner.moveTo(q.x, q.y)
            frame.moveTo(p.x, p.y)
        } else {
            outer.lineTo(p.x, p.y)
            inner.lineTo(q.x, q.y)
            frame.lineTo(p.x, p.y)
        }
    }
    for (i in 96 downTo 0) {
        val p = rail(i / 96f, false)
        frame.lineTo(p.x, p.y)
    }
    frame.close()
    drawPath(frame, palette.shade)
    for (i in 0 until 24) {
        val t = i / 24f
        val apex = rail((i + 0.5f) / 24f, true)
        drawLine(palette.pearl.copy(alpha = 0.75f), rail(t, false), apex, 1.6f)
        drawLine(palette.steel.copy(alpha = 0.53f), apex, rail((i + 1) / 24f, false), 2f)
    }
    drawPath(inner, palette.pearl, style = Stroke(5f))
    drawPath(outer, Color(0xFFF7F4F2), style = Stroke(11f))
}

private fun DrawScope.drawMainRearShell(palette: TheatrePalette) {
    val shell = Path().apply {
        moveTo(268f, 1148f)
        cubicTo(234f, 741f, 419f, 514f, 606f, 514f)
        cubicTo(766f, 514f, 912f, 778f, 845f, 1148f)
        close()
    }
    drawPath(
        shell,
        Brush.linearGradient(
            listOf(Color(0xFFFBF3EF), palette.pearl, palette.soft),
            Offset(720f, 549f), Offset(473f, 864f)
        )
    )
    clipPath(shell) {
        for (i in -4..24) {
            val x = 395f + i * 40f
            val slope = 0.31f + i * 0.042f
            val seam = Path().apply {
                moveTo(x + 48f + 220f * slope, 480f)
                quadraticTo(x - 100f - 120f * slope, 820f, x + 211f - 460f * slope, 1160f)
            }
            drawPath(seam, palette.shade.copy(alpha = 0.15f), style = Stroke(3f))
        }
        val shadow = Path().apply {
            moveTo(630f, 785f)
            cubicTo(761f, 843f, 826f, 993f, 820f, 1148f)
            lineTo(595f, 1148f)
            close()
        }
        drawPath(shadow, palette.shade.copy(alpha = 0.6f))
    }
    drawPath(shell, Color(0x99FFFFFF), style = Stroke(1f))
}

private fun DrawScope.drawFrontShell(palette: TheatrePalette) {
    val shell = Path().apply {
        moveTo(86f, 1153f)
        cubicTo(14f, 876f, 209f, 700f, 421f, 700f)
        cubicTo(612f, 700f, 778f, 890f, 709f, 1153f)
        close()
    }
    drawPath(
        shell,
        Brush.radialGradient(
            listOf(Color(0xFFFFF7F2), Color(0xFFF2EDED), palette.pearl, palette.soft),
            center = Offset(500f, 676f),
            radius = 627f
        )
    )
    // Fan from the podium, extending past the roof to avoid visible seam endpoints.
    clipPath(shell) {
        for (i in -22..22) {
            val seam = Path().apply {
                moveTo(375f + 15f * i, 1155f)
                cubicTo(368f + 22f * i, 1010f, 365f + 40f * i, 809f, 412f + 50f * i, 670f)
            }
            drawPath(seam, palette.shade.copy(alpha = 0.19f), style = Stroke(3f))
        }
    }
    drawPath(shell, Color(0xB3FFFFFF), style = Stroke(1.2f))
}

private fun DrawScope.drawPodiumAndWaterfront(palette: TheatrePalette) {
    // Main horizontal roof / podium.
    val upperDeck = Path().apply {
        moveTo(0f, 1134f)
        lineTo(466f, 1115f)
        lineTo(690f, 1124f)
        lineTo(1024f, 1111f)
        lineTo(1024f, 1156f)
        lineTo(0f, 1171f)
        close()
    }
    drawPath(
        upperDeck,
        Brush.verticalGradient(
            colors = listOf(palette.steel, palette.glass, palette.shade),
            startY = 1115f,
            endY = 1171f
        )
    )
    drawLine(palette.pearl.copy(alpha = 0.6f), Offset(0f, 1138f), Offset(1024f, 1120f), 3f)
    drawLine(palette.deep.copy(alpha = 0.4f), Offset(0f, 1164f), Offset(1024f, 1147f), 4f)

    // Structural supports below the deck.
    val supports = listOf(
        floatArrayOf(40f, 1153f, 130f, 1200f),
        floatArrayOf(385f, 1152f, 435f, 1201f),
        floatArrayOf(462f, 1150f, 503f, 1201f),
        floatArrayOf(850f, 1150f, 930f, 1197f)
    )
    supports.forEach { s ->
        drawRect(palette.steel, Offset(s[0], s[1]), Size(s[2] - s[0], s[3] - s[1]))
        drawRect(palette.shade.copy(alpha = 0.2f), Offset(s[0], s[1]), Size(12f, s[3] - s[1]))
    }

    // Recessed glass frontage.
    drawRect(palette.glass, Offset(132f, 1170f), Size(718f, 28f))
    for (x in 145..835 step 34) {
        drawLine(palette.soft.copy(alpha = 0.4f), Offset(x.toFloat(), 1172f), Offset(x.toFloat(), 1197f), 1.4f)
    }
    drawLine(palette.pearl.copy(alpha = 0.53f), Offset(132f, 1173f), Offset(850f, 1173f), 2f)

    // Small white entrance volume.
    val entrance = Path().apply {
        moveTo(276f, 1198f)
        cubicTo(283f, 1171f, 305f, 1165f, 324f, 1174f)
        cubicTo(343f, 1182f, 359f, 1192f, 363f, 1200f)
        lineTo(276f, 1200f)
        close()
    }
    drawPath(entrance, Color(0xFFEDEDEA))
    drawPath(
        Path().apply {
            moveTo(294f, 1198f)
            cubicTo(301f, 1180f, 319f, 1178f, 333f, 1185f)
            cubicTo(344f, 1190f, 349f, 1195f, 351f, 1200f)
            close()
        },
        palette.shade
    )
}

private fun DrawScope.drawShoreline(palette: TheatrePalette) {
    // Thin pale curb between promenade and rocks.
    drawRect(Color(0xFFD6D5CD), Offset(0f, 1202f), Size(1024f, 9f))
    drawRect(palette.soft, Offset(0f, 1211f), Size(1024f, 6f))

    // Low-poly breakwater stones.
    val stoneColors = listOf(
        palette.shade, Color(0xFFB5B7B0), palette.steel,
        Color(0xFFD0CFC5), palette.shade
    )
    for (i in 0..61) {
        val x = i * 17f - 3f
        val top = 1217f + (i % 3) * 3f
        val stone = Path().apply {
            moveTo(x, top + 9f)
            lineTo(x + 5f, top)
            lineTo(x + 14f, top + 2f)
            lineTo(x + 18f, top + 11f)
            lineTo(x + 11f, top + 17f)
            lineTo(x + 2f, top + 14f)
            close()
        }
        drawPath(stone, stoneColors[i % stoneColors.size])
    }

    // A narrow dark waterline beneath the rocks.
    drawPath(
        Path().apply {
            moveTo(0f, 1235f)
            cubicTo(240f, 1231f, 460f, 1240f, 680f, 1235f)
            cubicTo(820f, 1233f, 932f, 1240f, 1024f, 1235f)
            lineTo(1024f, SHORE_BOTTOM)
            lineTo(0f, SHORE_BOTTOM)
            close()
        },
        Color.Black.copy(alpha = 0.12f)
    )
}

private fun DrawScope.drawWaterRipples() {
    val light = Color.White.copy(alpha = 0.08f)
    val shade = Color.Black.copy(alpha = 0.05f)
    // Horizontal, softly rounded ripple strokes.
    for (i in 0..19) {
        val y = 1270f + i * 13.5f
        val left = (i * 47f) % 250f - 30f
        val width = 250f + (i % 5) * 75f
        val path = Path().apply {
            moveTo(left, y)
            cubicTo(left + width * 0.22f, y - 4f, left + width * 0.62f, y + 5f, left + width, y)
        }
        drawPath(
            path,
            color = if (i % 2 == 0) light else shade,
            style = Stroke(width = 7f + (i % 3) * 2f, cap = StrokeCap.Round)
        )
    }

    // Longer soft reflections near the bottom of the composition.
    for (i in 0..7) {
        val y = 1432f + i * 12f
        val x = 170f + (i % 3) * 70f
        val path = Path().apply {
            moveTo(x, y)
            cubicTo(x + 95f, y - 7f, x + 250f, y + 6f, x + 355f, y)
        }
        drawPath(path, shade, style = Stroke(width = 8f, cap = StrokeCap.Round))
    }

    // Gentle vertical reflections close to the right edge.
    for (i in 0..6) {
        val x = 936f + i * 8f
        drawLine(
            color = light,
            start = Offset(x, 1280f + i * 18f),
            end = Offset(x, 1432f + i * 10f),
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )
    }
}
