package com.greenaltambe.vela.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.ProgressStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** The styles [drawShapedProgress] draws; the others are drawn by [drawProgress] itself. */
internal val ProgressStyle.shaped: Boolean
    get() = when (this) {
        ProgressStyle.BLOCK, ProgressStyle.DOTS, ProgressStyle.SOUND_WAVE, ProgressStyle.COMET, ProgressStyle.NEON, ProgressStyle.EQUALIZER, ProgressStyle.LIQUID, ProgressStyle.HEARTBEAT -> true
        else -> false
    }

/** Half the room the Block style leaves round its handle. */
private val BLOCK_GAP = 6.dp

/** What every shaped style needs to know about the bar: where things are on the x axis and which colour belongs there. */
private class Bar(
    val g: ScrubGeometry, val cy: Float, val xNow: Float,
    /** The x ranges of the chapters, with the gaps between them left out. One range when there are none. */
    val chapters: List<ClosedFloatingPointRange<Float>>,
    val hovered: ClosedFloatingPointRange<Float>?,
    val spans: MarkerSpans,
    val color: Color, val trackColor: Color, val bufferedColor: Color, val xBuffered: Float,
    /** From 1 up to about 1.3 while the bar is dragged. */
    val swell: Float,
) {
    fun isHovered(x: Float) = hovered != null && x in hovered

    /** The colour at [x] of a style made of separate pieces, each with [half] of its room on either side, so that a short marker still colours one. */
    fun colorAt(x: Float, half: Float): Color {
        val played = x <= xNow
        (if (played) spans.played else spans.unplayed).firstOrNull { it.x0 <= x + half && it.x1 >= x - half }?.let { return if (played) it.color else it.color.faint() }
        return if (played) color else if (x <= xBuffered) bufferedColor else trackColor
    }

    /** Whether a piece at [x] makes room for the gap between two chapters. Not where chapters are so short that little would be left. */
    fun isGap(x: Float, half: Float): Boolean =
        chapters.size > 1 && g.trackWidth / chapters.size > half * 8f && (1 until chapters.size).any { i -> ((chapters[i - 1].endInclusive + chapters[i].start) / 2f).let { it > x - half && it <= x + half } }
}

/** A marker that has not been reached is a little fainter, as in the other styles. */
private fun Color.faint() = copy(alpha = alpha * 0.85f)

private fun DrawScope.pill(x0: Float, x1: Float, cy: Float, height: Float, color: Color, alpha: Float = 1f) {
    if (x1 > x0) drawRoundRect(color, Offset(x0, cy - height / 2f), Size(x1 - x0, height), CornerRadius(height / 2f), alpha = alpha)
}

/** The parts of the chapters between [from] and [to]. */
private inline fun Bar.pieces(from: Float, to: Float, draw: (Float, Float, Boolean) -> Unit) {
    for (c in chapters) {
        val x0 = maxOf(c.start, from)
        val x1 = minOf(c.endInclusive, to)
        if (x1 > x0) draw(x0, x1, c == hovered)
    }
}

/** The flat line ahead of [from]: the track, what is buffered of it and the markers on it. */
private fun DrawScope.rest(bar: Bar, from: Float, height: Dp) = with(bar) {
    val h = height.toPx() * swell
    fun tall(hover: Boolean) = if (hover) maxOf(h * 1.6f, h + 2.dp.toPx()) else h
    pieces(from, g.trackEnd) { a, b, hover ->
        pill(a, b, cy, tall(hover), trackColor)
        pill(a, minOf(b, xBuffered), cy, tall(hover), bufferedColor)
    }
    for (s in spans.unplayed) pill(maxOf(s.x0, from), s.x1, cy, tall(isHovered((s.x0 + s.x1) / 2f)), s.color.faint())
}

/** Draws with [color] everywhere in the played chapters, then again with each marker's colour where that marker is. */
private inline fun DrawScope.playedParts(bar: Bar, draw: DrawScope.(Color) -> Unit) {
    bar.pieces(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY) { a, b, _ ->
        // The outer ends stay open, for round ends and glow.
        clipRect(left = if (a <= bar.g.trackStart) 0f else a, top = 0f, right = if (b >= bar.g.trackEnd) size.width else b, bottom = size.height) { draw(bar.color) }
    }
    for (s in bar.spans.played) clipRect(left = s.x0, top = 0f, right = s.x1, bottom = size.height) { draw(s.color) }
}

/**
 * Draws one of the [shaped] styles. [time] is the bar's clock in seconds ([rememberBarClock]); the styles that do not move ignore it. All of them show
 * the chapters, the buffered part, the SponsorBlock markers and the chapter under the mouse, and swell while they are dragged. [core] is what the
 * light of Comet and Neon burns towards.
 */
internal fun DrawScope.drawShapedProgress(
    style: ProgressStyle, g: ScrubGeometry, xNow: Float, color: Color, trackColor: Color, bufferedColor: Color, buffered: Float?, markers: List<ScrubMarker>,
    chapters: List<ClosedFloatingPointRange<Float>>, hovered: Int?, time: Float, grow: Float, boldScale: Float, core: Color,
) {
    val spans = markerSpans(markers, g, xNow, if (style == ProgressStyle.BLOCK) BLOCK_GAP.toPx() else 0f, minFlatWidth = 3.dp.toPx(), segments = chapters)
    val swell = 1f + 0.3f * ((boldScale - 1f) / 0.55f).coerceIn(0f, 1f)
    val bar = Bar(g, size.height / 2f, xNow, chapters, hovered?.let { chapters.getOrNull(it) }, spans, color, trackColor, bufferedColor, buffered?.let { g.xFor(it) } ?: g.trackStart, swell)
    when (style) {
        ProgressStyle.BLOCK -> block(bar, grow)
        ProgressStyle.DOTS -> dots(bar)
        ProgressStyle.SOUND_WAVE -> soundWave(bar)
        ProgressStyle.EQUALIZER -> equalizer(bar, time)
        ProgressStyle.COMET -> comet(bar, time, core)
        ProgressStyle.NEON -> neon(bar, time, core)
        ProgressStyle.LIQUID -> liquid(bar, time, core)
        ProgressStyle.HEARTBEAT -> heartbeat(bar, time)
        else -> Unit
    }
}

/** A thick bar that parts around an upright handle, with a dot where it ends. */
private fun DrawScope.block(bar: Bar, grow: Float) = with(bar) {
    val gap = BLOCK_GAP.toPx()
    val h = 12.dp.toPx() * swell
    fun tall(hover: Boolean) = if (hover) h * 1.25f else h
    rest(bar, xNow + gap, 12.dp)
    pieces(g.trackStart, xNow - gap) { a, b, hover -> pill(a, b, cy, tall(hover), color) }
    for (s in spans.played) pill(s.x0, s.x1, cy, h, s.color)
    val end = g.trackEnd - 6.dp.toPx()
    if (xNow + gap < end - 4.dp.toPx()) drawCircle(color, 2.dp.toPx(), Offset(end, cy))
    val handle = 26.dp.toPx() * minOf(grow, 1.35f)
    drawRoundRect(color, Offset(xNow - 2.dp.toPx(), cy - handle / 2f), Size(4.dp.toPx(), handle), CornerRadius(2.dp.toPx()))
}

/** A row of beads: the played ones are big, and the one being played grows into it. */
private fun DrawScope.dots(bar: Bar) = with(bar) {
    val count = (g.trackWidth / 12.dp.toPx()).toInt().coerceAtLeast(1)
    val step = g.trackWidth / count
    for (i in 0..count) {
        val x = g.trackStart + i * step
        if (isGap(x, step / 2f)) continue
        val played = ((xNow - x) / step + 0.5f).coerceIn(0f, 1f)
        val r = (2f + 2.4f * played).dp.toPx() * swell * (if (isHovered(x)) 1.25f else 1f)
        drawCircle(colorAt(x, step / 2f), r, Offset(x, cy))
    }
}

/** Upright lines of different heights, as a music app shows a song. The heights are a fixed pattern: the real sound is not known beforehand. */
private fun DrawScope.soundWave(bar: Bar) = with(bar) {
    val count = (g.trackWidth / 5.dp.toPx()).toInt().coerceAtLeast(1)
    val step = g.trackWidth / count
    val w = 3.dp.toPx()
    for (i in 0..count) {
        val x = g.trackStart + i * step
        if (isGap(x, step / 2f)) continue
        val loud = noise(i, 301).pow(1.3f) * (0.55f + 0.45f * sin(i * 0.23f))
        val h = (5f + 24f * loud).dp.toPx() * swell * (if (isHovered(x)) 1.2f else 1f)
        drawRoundRect(colorAt(x, step / 2f), Offset(x - w / 2f, cy - h / 2f), Size(w, h), CornerRadius(w / 2f))
    }
}

/** A plain line with bars that dance on it just behind the playhead. */
private fun DrawScope.equalizer(bar: Bar, time: Float) = with(bar) {
    val line = 3.dp.toPx() * swell
    rest(bar, xNow, 3.dp)
    pieces(g.trackStart, xNow) { a, b, hover -> pill(a, b, cy, if (hover) line * 1.6f else line, color) }
    for (s in spans.played) pill(s.x0, s.x1, cy, line, s.color)
    val step = 6.dp.toPx()
    val w = 4.dp.toPx()
    for (i in 0 until 14) {
        val x = xNow - w / 2f - i * step
        if (x - w / 2f < g.trackStart) break
        val near = 1f - i / 14f
        val h = (2f + 15f * near * abs(sin(time * (2.2f + noise(i, 302) * 3f) + i * 1.7f))).dp.toPx() * swell
        drawRoundRect(colorAt(x, 0f), Offset(x - w / 2f, cy - line / 2f - h), Size(w, h + line / 2f), CornerRadius(1.5f.dp.toPx()), alpha = 0.3f + 0.7f * near)
    }
}

/** A bright head with a tail that fades towards the start, and sparks that fall behind. */
private fun DrawScope.comet(bar: Bar, time: Float, core: Color) = with(bar) {
    rest(bar, xNow, 2.dp)
    val head = 5.dp.toPx() * swell
    val length = xNow - g.trackStart
    if (length > 1f) {
        val tail = Path().apply {
            moveTo(g.trackStart, cy - 1.dp.toPx())
            lineTo(xNow, cy - head * 0.9f)
            lineTo(xNow, cy + head * 0.9f)
            lineTo(g.trackStart, cy + 1.dp.toPx())
            close()
        }
        playedParts(bar) { c -> drawPath(tail, Brush.horizontalGradient(listOf(c.copy(alpha = 0.35f), c), startX = g.trackStart, endX = xNow)) }
        val reach = minOf(90.dp.toPx(), length)
        for (i in 0 until 9) {
            val life = (time * 0.5f + noise(i, 303)).let { it - floor(it) }
            val y = cy + (noise(i, 304) - 0.5f) * 30.dp.toPx() * life
            drawCircle(lerp(color, core, 0.5f), (0.4f + 1.6f * (1f - life)).dp.toPx(), Offset(xNow - life * reach, y), alpha = (1f - life) * 0.9f)
        }
    }
    glow(Offset(xNow, cy), head * 3f, color)
    drawCircle(core, head, Offset(xNow, cy))
}

private fun DrawScope.glow(at: Offset, radius: Float, color: Color) =
    drawCircle(Brush.radialGradient(0f to color.copy(alpha = 0.8f), 0.4f to color.copy(alpha = 0.4f), 1f to color.copy(alpha = 0f), center = at, radius = radius), radius, at)

/** The light round the tube, widest first: height in dp to opacity. */
private val NEON_LIGHT = listOf(24f to 0.05f, 18f to 0.08f, 13f to 0.14f, 9f to 0.28f)

/** A glowing tube that breathes about once in three and a half seconds. */
private fun DrawScope.neon(bar: Bar, time: Float, core: Color) = with(bar) {
    rest(bar, xNow + 4.dp.toPx(), 3.dp)
    val breath = 0.75f + 0.25f * sin(time * 1.8f)
    playedParts(bar) { c ->
        for ((height, alpha) in NEON_LIGHT) { val out = (height - 5f).dp.toPx() / 2f; pill(g.trackStart - out, xNow + out, cy, height.dp.toPx() * swell, c, alpha * breath) }
        pill(g.trackStart, xNow, cy, 5.dp.toPx() * swell, c)
    }
    pieces(g.trackStart + 1.5f.dp.toPx(), xNow - 1.5f.dp.toPx()) { a, b, _ -> pill(a, b, cy, 1.8f.dp.toPx() * swell, core, 0.5f + 0.4f * breath) }
}

/** A glass tube filled up to the playhead; the front of the liquid sways and bubbles drift in it. */
private fun DrawScope.liquid(bar: Bar, time: Float, core: Color) = with(bar) {
    val h = 14.dp.toPx() * swell
    val top = cy - h / 2f
    // Near the ends the front stands upright: there is no room for it to sway.
    val room = minOf(xNow - g.trackStart, g.trackEnd - xNow).coerceAtLeast(0f)
    val sway = minOf(4.dp.toPx(), room)
    fun front(ahead: Float) = Path().apply {
        moveTo(g.trackStart, top)
        for (i in 0..14) lineTo(xNow + ahead + sway * sin(i * 0.35f + time * 3f + ahead), top + h * i / 14f)
        lineTo(g.trackStart, top + h)
        close()
    }
    val behind = front(minOf(5.dp.toPx(), room))
    val before = front(0f)
    pieces(g.trackStart, g.trackEnd) { a, b, hover ->
        val glass = Path().apply { addRoundRect(RoundRect(Rect(a, top, b, top + h), CornerRadius(h / 2f))) }
        clipPath(glass) {
            drawPath(glass, trackColor, alpha = 0.45f)
            if (xBuffered > a) drawRect(bufferedColor, Offset(a, top), Size(minOf(b, xBuffered) - a, h), alpha = 0.45f)
            for (s in spans.unplayed) drawRect(s.color.faint(), Offset(s.x0, top), Size(s.x1 - s.x0, h))
            if (xNow > g.trackStart) {
                drawPath(behind, color, alpha = 0.45f)
                drawPath(before, color)
                for (s in spans.played) clipRect(left = s.x0, top = top, right = s.x1, bottom = top + h) { drawPath(before, s.color) }
                val length = xNow - g.trackStart - 8.dp.toPx()
                if (length > 0f) for (i in 0 until 5) {
                    val along = (time * 0.12f + noise(i, 305)).let { it - floor(it) }
                    drawCircle(core, 1.3f.dp.toPx(), Offset(g.trackStart + along * length, cy + 4.dp.toPx() * sin(time + i * 2f)), alpha = 0.6f)
                }
            }
        }
        drawPath(glass, trackColor, style = Stroke((if (hover) 2.5f else 1.5f).dp.toPx()))
    }
}

/** How far the pulse stands off the line, in dp (up is negative), [d] dp past its middle: a small bump, a dip, the spike and its recoil. */
private fun pulse(d: Float): Float = when {
    d in -20f..-12f -> -4f * sin((d + 20f) / 8f * PI.toFloat())
    d in -7f..-3f -> (d + 7f) * 1.25f
    d in -3f..2f -> 5f - (d + 3f) * 5f
    d in 2f..7f -> -20f + (d - 2f) * 5.8f
    d in 7f..10f -> 9f - (d - 7f) * 3f
    else -> 0f
}

/** How far one heartbeat is behind the next, and how fast they run along the line, in dp. */
private const val BEAT_SPACING = 140f
private const val BEAT_SPEED = 62f

/** A thin line with heartbeats running along it to the playhead. */
private fun DrawScope.heartbeat(bar: Bar, time: Float) = with(bar) {
    rest(bar, xNow, 2.dp)
    val length = xNow - g.trackStart
    if (length > 1f) {
        val ease = 10.dp.toPx()
        val path = Path().apply {
            moveTo(g.trackStart, cy)
            var x = g.trackStart
            while (x < xNow) {
                x = minOf(x + 1.dp.toPx(), xNow)
                val along = (x - g.trackStart).toDp().value - time * BEAT_SPEED
                val d = along.mod(BEAT_SPACING) - 24f
                lineTo(x, cy + pulse(d).dp.toPx() * minOf(1f, (x - g.trackStart) / ease, (xNow - x) / ease))
            }
        }
        playedParts(bar) { c -> drawPath(path, c, style = Stroke(2.5f.dp.toPx() * swell, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }
    drawCircle(color, 5.dp.toPx() * swell, Offset(xNow, cy))
}
