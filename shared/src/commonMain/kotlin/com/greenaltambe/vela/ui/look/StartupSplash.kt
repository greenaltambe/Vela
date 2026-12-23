package com.greenaltambe.vela.ui.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.theme.ExtraColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** The red of the launcher icon and of Android's own start screen (`vela_splash`): the same under every colour scheme, so that the hand-over does not flash. */
private val BrandRed = Color(0xFFBB1614)

/** The logo's [Mark.CROP] square as large as Android 12+ draws it on its start screen: a 288 dp icon, 0.155 of its 108 units to one unit of the mark. */
private val MarkSize = (Mark.CROP * 0.155f * 288f / 108f).dp

/**
 * The start-up screen. Its first frame is what Android's own start screen shows, the logo still in the middle on the brand red. The sea rises under it,
 * the ship lifts its bow on the first wave, and once [isReady] says the page is there (or after [maxMs]) it sails off to the right while the sea drains
 * away over the app. About half a second when the app is ready, about one at most. A tap sends the ship off at once; while it leaves, touches reach the
 * app. Then it calls [onFinished] (the caller drops it from the tree). With Reduce motion the caller does not show it at all.
 */
@Composable
fun StartupSplash(isReady: () -> Boolean, onFinished: () -> Unit, modifier: Modifier = Modifier, maxMs: Long = 750, minDwellMs: Long = 220) {
    val foam = ExtraColors.onMedia
    val deepWater = ExtraColors.mediaBackground
    val sail = remember { PathParser().parsePathString(Mark.SAIL).toPath() }
    val jib = remember { PathParser().parsePathString(Mark.JIB).toPath() }
    val mast = remember { PathParser().parsePathString(Mark.MAST).toPath() }
    val hull = remember { PathParser().parsePathString(Mark.HULL).toPath() }

    val rise = remember { Animatable(0f) }   // 0..1: the sea coming up from the bottom edge
    val leave = remember { Animatable(0f) }  // 0..1: the ship speeding off, the sea running down, the sky fading to reveal the app
    var skipped by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }

    val wobble = rememberInfiniteTransition(label = "sea")
    val phase1 by wobble.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "w1")
    val phase2 by wobble.animateFloat(0f, 1f, infiniteRepeatable(tween(3700, easing = LinearEasing)), label = "w2")
    val phase3 by wobble.animateFloat(0f, 1f, infiniteRepeatable(tween(1900, easing = LinearEasing)), label = "w3")
    val swell by wobble.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "swell") // the ship on the waves; starts level

    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        launch { rise.animateTo(1f, tween(minDwellMs.toInt(), easing = FastOutSlowInEasing)) }
        while (!skipped) {
            val passed = (withFrameNanos { it } - start) / 1_000_000
            if (passed >= maxMs || (passed >= minDwellMs && isReady())) break
        }
        leaving = true
        leave.animateTo(1f, tween(260, easing = LinearEasing))
        onFinished()
    }

    val touches = if (leaving) Modifier else Modifier.pointerInput(Unit) { detectTapGestures(onPress = { skipped = true }) }
    Box(modifier.fillMaxSize().then(touches).testTag("startup.splash")) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val boat = MarkSize.toPx()
            val k = boat / Mark.CROP
            val up = rise.value
            // The ship is gone before the sky is, and the sea falls faster and faster.
            val dash = SPEED_UP.transform((leave.value / 0.85f).coerceAtMost(1f))
            val drain = SPEED_UP.transform(leave.value)
            val sky = 1f - FastOutSlowInEasing.transform(((leave.value - 0.25f) / 0.75f).coerceIn(0f, 1f))
            val wave = sin(swell * 2f * PI.toFloat())
            val cx = w / 2f + dash * (w / 2f + boat)
            val cy = h / 2f - wave * boat * 0.02f
            // The waterline: rises from the bottom edge at the start, falls away at the end.
            val rest = h / 2f + boat * 0.40f
            val level = rest + (1f - up) * (h - rest) + drain * (h - rest + boat * 0.3f)
            drawRect(BrandRed, alpha = sky)

            fun wave(baseline: Float, amp: Float, length: Float, phase: Float, deep: Float) {
                val edge = Path()
                var px = 0f
                while (px <= w + 8f) {
                    val py = baseline + amp * sin(((px / length) + phase) * 2f * PI.toFloat())
                    if (px == 0f) edge.moveTo(px, py) else edge.lineTo(px, py)
                    px += 8f
                }
                val area = Path().apply { addPath(edge); lineTo(w + 8f, h + boat); lineTo(0f, h + boat); close() }
                drawPath(area, deepWater.copy(alpha = deep * sky))
                drawPath(edge, foam.copy(alpha = 0.55f * sky), style = Stroke(width = boat * 0.018f, cap = StrokeCap.Round))
            }
            // Back wave, then the ship (bow up on the swell, more as it speeds off), then the nearer waves in front of its hull.
            wave(level - boat * 0.02f, boat * 0.035f, boat * 1.5f, phase2, 0.06f)
            rotate(degrees = -(wave * 3.5f + dash * 6f), pivot = Offset(cx, h / 2f + boat * 0.40f)) {
                withTransform({ translate(cx - boat / 2f - (Mark.CENTER_X - Mark.CROP / 2f) * k, cy - boat / 2f - (Mark.CENTER_Y - Mark.CROP / 2f) * k); scale(k, k, Offset.Zero) }) {
                    drawPath(sail, foam); drawPath(jib, foam)
                    drawPath(mast, foam, style = Stroke(width = Mark.MAST_WIDTH, cap = StrokeCap.Round))
                    drawPath(hull, foam)
                }
            }
            wave(level + boat * 0.035f, boat * 0.05f, boat * 1.1f, -phase1, 0.10f)
            wave(level + boat * 0.11f, boat * 0.06f, boat * 0.8f, phase3, 0.16f)
        }
    }
}

private val SPEED_UP = CubicBezierEasing(0.5f, 0f, 0.9f, 0.6f)
