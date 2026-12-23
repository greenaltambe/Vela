package com.greenaltambe.vela.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** The side of a bar that faces the page. */
enum class BarEdge { TOP, BOTTOM, END }

/**
 * The thin line where a bar ends and the page begins. Every bar draws it here, with [VelaSurfaces.line], so that they all look the same. It is a whole number of
 * pixels wide: at a display scale such as 125 % a line of 1.25 pixels would be smeared over two of them, and differently at each edge.
 */
fun Modifier.edgeLine(color: Color, edge: BarEdge): Modifier = drawWithContent {
    drawContent()
    val w = 1.dp.roundToPx().coerceAtLeast(1).toFloat()
    val across = Size(size.width, w)
    when (edge) {
        BarEdge.TOP -> drawRect(color, size = across)
        BarEdge.BOTTOM -> drawRect(color, Offset(0f, size.height - w), across)
        BarEdge.END -> drawRect(color, Offset(if (layoutDirection == LayoutDirection.Ltr) size.width - w else 0f, 0f), Size(w, size.height))
    }
}
