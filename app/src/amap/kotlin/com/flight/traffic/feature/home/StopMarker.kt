package com.flight.traffic.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.flight.traffic.R
import kotlin.math.roundToInt

// Create one descriptor per loaded map, shared by all of its station markers.
internal fun stopMarkerIcon(context: Context): BitmapDescriptor {
    val side = (32 * context.resources.displayMetrics.density).roundToInt()
    val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val sign = checkNotNull(context.getDrawable(R.drawable.ic_bus_stop)).mutate()
    sign.setBounds(0, 0, side, side)
    val unit = side / 24f
    canvas.drawRoundRect(
        5 * unit, 2.5f * unit, 19 * unit, 15.5f * unit, 2 * unit, 2 * unit,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE },
    )
    sign.setTint(Color.rgb(31, 69, 114))
    sign.draw(canvas)
    return BitmapDescriptorFactory.fromBitmap(bitmap)
}
