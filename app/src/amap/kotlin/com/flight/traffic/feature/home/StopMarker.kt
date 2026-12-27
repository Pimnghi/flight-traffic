package com.flight.traffic.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.amap.api.maps.model.BitmapDescriptorFactory

// Match the bus basemap's sign while keeping app markers individually clickable.
@Composable
internal fun rememberStopIcon() = with(LocalDensity.current) {
    val size = 28.dp.roundToPx()
    remember(size) {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(size / 28f, size / 28f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun panel(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Long) {
            paint.color = color.toInt()
            canvas.drawRoundRect(x, y, x + w, y + h, radius, radius, paint)
        }
        paint.color = android.graphics.Color.WHITE
        paint.setShadowLayer(1.2f, 0f, 0.7f, 0x66000000)
        canvas.drawPath(Path().apply {
            moveTo(10f, 22f)
            lineTo(14f, 28f)
            lineTo(18f, 22f)
            close()
        }, paint)
        panel(2f, 1f, 24f, 24f, 6f, 0xFFFFFFFF)
        paint.clearShadowLayer()
        panel(4f, 3f, 20f, 20f, 4f, 0xFF00AA92)
        panel(5.5f, 7f, 17f, 7.5f, 1.5f, 0xFFFFFFFF)
        panel(7f, 8.5f, 6f, 4.5f, 0.8f, 0xFFED6064)
        repeat(2) { panel(14f, 8.5f + it * 2.8f, 7f, 1.7f, 0.6f, 0xFFC6EFE8) }
        repeat(5) { panel(6.5f + it * 3.25f, 16f, 2f, 3.5f, 0.6f, 0xFF43CBB3) }
        lazy { BitmapDescriptorFactory.fromBitmap(bitmap) }
    }
}
