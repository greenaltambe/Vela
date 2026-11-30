package com.greenaltambe.vela

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.toPath
import com.greenaltambe.vela.ui.theme.IconShape
import kotlin.math.roundToInt

/** An app icon as a 24 dp white bitmap, for the system surfaces that take an [android.graphics.drawable.Icon] instead of a Compose vector. */
internal fun iconBitmap(shape: IconShape, density: Float): Bitmap {
    val size = (24 * density).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(size / shape.grid, size / shape.grid)
    canvas.translate(0f, shape.lift)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    for (d in shape.paths) canvas.drawPath(addPathNodes(d).toPath().asAndroidPath(), paint)
    return bitmap
}
