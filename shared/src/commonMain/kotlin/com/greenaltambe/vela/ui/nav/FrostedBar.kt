package com.greenaltambe.vela.ui.nav

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * What lets a bar laid over a page show that page blurred behind itself, as YouTube's bottom bar does. The page is marked as the source
 * ([recordsBackdrop]); the bar blurs what is behind it ([frostedBackdrop]). The drawing is done by the Haze library: on Android 12 and newer and on
 * desktop it blurs; on older Android it draws a more opaque tint instead.
 */
@Stable
class BarBackdrop internal constructor(internal val state: HazeState)

@Composable
fun rememberBarBackdrop(): BarBackdrop {
    val state = rememberHazeState()
    return remember(state) { BarBackdrop(state) }
}

/** On the page: it is what the bar blurs. It still draws as usual. */
fun Modifier.recordsBackdrop(backdrop: BarBackdrop): Modifier = hazeSource(backdrop.state)

/**
 * On the bar: blurs the page behind it and lays [tint] over the blur. [fallbackTint] is what is drawn instead where blur is not available (it is more opaque, so the
 * icons and names stay readable over a sharp page). [base] fills anything the blur has no page for, such as the strip under the gesture area. While [active] says no, nothing is drawn.
 */
@Composable
fun Modifier.frostedBackdrop(backdrop: BarBackdrop, tint: Color, fallbackTint: Color, base: Color, radius: Dp = 28.dp, active: () -> Boolean = { true }): Modifier {
    val style = remember(tint, fallbackTint, base, radius) {
        HazeBlurStyle {
            // [active] may read animated state (the mini player is frosted only while collapsed): the effect follows it without recomposition.
            val on = active()
            blurEnabled(on)
            alpha(if (on) 1f else 0f)
            blurRadius(radius)
            backgroundColor(base)
            noiseFactor(0f)
            colorEffects(listOf(HazeColorEffect.tint(tint)))
            fallbackColorEffect(HazeColorEffect.tint(fallbackTint))
        }
    }
    return hazeBlur(input = HazeInput.Sources(backdrop.state), style = style)
}

/** On a header laid over a page: it takes the clicks that land on its empty parts, which would otherwise reach whatever is hidden behind it. */
fun Modifier.holdsClicks(): Modifier = pointerInput(Unit) {}

/**
 * One frosted surface for a bar, or for neighbours that should read as one piece, such as the top bar with Home's chip strip. With a [backdrop] the page behind is blurred under a light tint; without one (no blur on this platform) it is a nearly opaque tint.
 * [edge] draws a hairline along the side facing the page.
 */
@Composable
fun Modifier.frostedArea(backdrop: BarBackdrop?, base: Color, edge: Color? = null, edgeAtBottom: Boolean = true): Modifier {
    val frosted = if (backdrop != null) frostedBackdrop(backdrop, base.copy(alpha = 0.62f), base.copy(alpha = 0.94f), base) else background(base.copy(alpha = 0.94f))
    if (edge == null) return frosted
    return frosted.drawWithContent {
        drawContent()
        val h = 1.dp.toPx()
        drawRect(edge, topLeft = Offset(0f, if (edgeAtBottom) size.height - h else 0f), size = Size(size.width, h))
    }
}
