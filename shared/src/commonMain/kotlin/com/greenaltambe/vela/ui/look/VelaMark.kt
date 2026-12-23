package com.greenaltambe.vela.ui.look

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Vela's mark: the boat of the launcher icon, in the theme's colours (red sails and hull, the mast in the text colour). The numbers are the ones of
 * `tools/make-icon.py`, in a 512-unit square around the art (x 140..402, y 57..392).
 */
internal object Mark {
    const val CENTER_X = 266f; const val CENTER_Y = 229f; const val CROP = 340f
    const val SAIL = "M242,76C328,128 394,216 402,312C402,318 398,320 392,320L252,320C246,320 242,316 242,310Z"
    const val JIB = "M202,154C176,204 162,260 158,312C158,318 162,320 168,320L202,320Z"
    const val MAST = "M222,66L222,316"; const val MAST_WIDTH = 17f
    const val HULL = "M140,336L394,336C386,372 356,392 324,392L200,392C170,392 150,372 140,336Z"
}

@Composable
fun VelaMark(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val sail = remember { PathParser().parsePathString(Mark.SAIL).toPath() }
    val jib = remember { PathParser().parsePathString(Mark.JIB).toPath() }
    val mast = remember { PathParser().parsePathString(Mark.MAST).toPath() }
    val hull = remember { PathParser().parsePathString(Mark.HULL).toPath() }
    val one = com.greenaltambe.vela.ui.theme.LocalSeekColor.current ?: MaterialTheme.colorScheme.primary // Open water: the logo is red like the seek bar
    val look = com.greenaltambe.vela.ui.theme.Accent.look
    val red = remember(one, look) { look?.let { androidx.compose.ui.graphics.Brush.horizontalGradient(it.progress, 140f, 402f) } ?: androidx.compose.ui.graphics.SolidColor(one) }
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / Mark.CROP
        withTransform({ translate(-(Mark.CENTER_X - Mark.CROP / 2) * k, -(Mark.CENTER_Y - Mark.CROP / 2) * k); scale(k, k, Offset.Zero) }) {
            drawPath(sail, red); drawPath(jib, red)
            drawPath(mast, ink, style = Stroke(width = Mark.MAST_WIDTH, cap = StrokeCap.Round))
            drawPath(hull, red)
        }
    }
}
