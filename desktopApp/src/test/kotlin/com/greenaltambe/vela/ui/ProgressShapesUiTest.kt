@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.ProgressStyle
import com.greenaltambe.vela.ui.components.ScrubMarker
import com.greenaltambe.vela.ui.components.drawProgress
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The progress bars made of shapes, from Block to Heartbeat: each has to say the same things as the straight line, whatever it looks like. */
class ProgressShapesUiTest {
    private val still = listOf(ProgressStyle.BLOCK, ProgressStyle.DOTS, ProgressStyle.SOUND_WAVE)
    private val moving = listOf(ProgressStyle.COMET, ProgressStyle.NEON, ProgressStyle.EQUALIZER, ProgressStyle.LIQUID, ProgressStyle.HEARTBEAT)
    private val blue = Color(0xFF0000FF)
    private val red = Color(0xFFFF0000)

    private fun draw(
        style: ProgressStyle, shown: Float = 0.5f, time: Float = 0.5f, markers: List<ScrubMarker> = emptyList(), ticks: List<Float> = emptyList(),
        buffered: Float? = null, hovered: Float? = null, boldScale: Float = 1f,
    ): ImageBitmap {
        val bmp = ImageBitmap(400, 48)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bmp), Size(400f, 48f)) {
            drawProgress(
                style, shown, listOf(blue, blue), Color.White, Color(0xFF888888), Color(0xFF00FF00), Color.Black, buffered = buffered, markers = markers, ticks = ticks,
                wavePhase = time, hoveredFraction = hovered, boldScale = boldScale,
            )
        }
        return bmp
    }

    private fun count(bmp: ImageBitmap, columns: IntRange, match: (Color) -> Boolean): Int = bmp.toPixelMap().let { px -> columns.sumOf { x -> (0 until 48).count { y -> match(px[x, y]) } } }
    private fun differing(a: ImageBitmap, b: ImageBitmap): Int { val pa = a.toPixelMap(); val pb = b.toPixelMap(); return (0 until 400).sumOf { x -> (0 until 48).count { y -> pa[x, y] != pb[x, y] } } }
    private val isBlue = { c: Color -> c.alpha > 0.3f && c.blue > 0.6f && c.red < 0.4f && c.green < 0.4f }
    private val isRed = { c: Color -> c.alpha > 0.4f && c.red > 0.6f && c.green < 0.4f && c.blue < 0.4f }

    @Test fun thePlayedPartHasTheAccentAndTheRestTheTrack() = (still + moving).forEach { s ->
        val bmp = draw(s)
        assertTrue(count(bmp, 20..180, isBlue) > 60, "$s: no accent on the played part")
        assertEquals(0, count(bmp, 230..375, isBlue), "$s: accent far ahead of the playhead")
        assertTrue(count(bmp, 230..375) { it.alpha > 0.3f } > 60, "$s: no track ahead")
    }

    @Test fun markersShowOnBothSidesOfThePlayheadAlsoShortOnes() = (still + moving).forEach { s ->
        val bmp = draw(s, markers = listOf(ScrubMarker(0.2f, 0.3f, red), ScrubMarker(0.7f, 0.8f, red)))
        assertTrue(count(bmp, 75..130, isRed) > 20, "$s: no marker on the played part")
        assertTrue(count(bmp, 270..330, isRed) > 20, "$s: no marker ahead")
        assertTrue(count(draw(s, markers = listOf(ScrubMarker(0.75f, 0.752f, red))), 280..320, isRed) > 2, "$s: a short marker is lost")
    }

    @Test fun chaptersAreSetApartOnBothSides() = (still + moving).forEach { s ->
        // Where there is a gap a whole column near the boundary is empty but for a glow. Liquid and the others cut the line, Dots and Sound wave leave out a piece.
        val bmp = draw(s, ticks = listOf(0.25f, 0.75f))
        val px = bmp.toPixelMap()
        for (range in listOf(92..112, 288..308)) assertTrue(range.any { x -> (0 until 48).all { y -> px[x, y].alpha < 0.75f } }, "$s: no gap between chapters in $range")
        // Very many chapters must not eat the bar.
        assertTrue(count(draw(s, ticks = (1..60).map { it / 61f }), 20..375) { it.alpha > 0.3f } > 100, "$s: nothing left with many chapters")
    }

    @Test fun theBufferedPartAndTheChapterUnderTheMouseShow() = (still + moving).forEach { s ->
        assertTrue(count(draw(s, buffered = 0.8f), 230..310) { it.green > 0.6f && it.red < 0.4f && it.alpha > 0.2f } > 30, "$s: the buffered part does not show")
        val ticks = listOf(0.25f, 0.75f)
        assertTrue(differing(draw(s, ticks = ticks), draw(s, ticks = ticks, hovered = 0.9f)) > 20, "$s: the chapter under the mouse does not stand out")
        assertTrue(differing(draw(s), draw(s, boldScale = 1.55f)) > 40, "$s: dragging changes nothing")
    }

    @Test fun onlyTheMovingStylesMove() {
        for (s in still) { assertTrue(!s.moves); assertEquals(0, differing(draw(s, time = 0.5f), draw(s, time = 1.1f)), "$s moved") }
        for (s in moving) { assertTrue(s.moves); assertTrue(differing(draw(s, time = 0.5f), draw(s, time = 1.1f)) > 20, "$s stands still") }
    }

    @Test fun theEndsOfTheBarDrawWithoutFailing() = (still + moving).forEach { s ->
        for (shown in listOf(0f, 0.001f, 0.999f, 1f)) assertTrue(count(draw(s, shown = shown), 0..399) { it.alpha > 0.3f } > 60, "$s: nothing drawn at $shown")
    }

    @Test fun picture() {
        picturesOnly()
        runDesktopComposeUiTest(1000, 1500) {
            setContent {
                Column(Modifier.background(Color(0xFF101010)).padding(12.dp)) {
                    for (s in ProgressStyle.entries) androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth()) {
                        val states = listOf<androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit>(
                            { bar(s, 0.45f) }, { bar(s, 0.45f, listOf(0.12f, 0.3f, 0.6f, 0.8f), listOf(ScrubMarker(0.18f, 0.26f, Color(0xFF00D400)), ScrubMarker(0.65f, 0.72f, Color(0xFFFFFF00))), 0.7f) },
                            { bar(s, 0.45f, bold = 1.55f) }, { bar(s, 0.02f) },
                        )
                        for (draw in states) Canvas(Modifier.weight(1f).height(56.dp)) { draw() }
                    }
                }
            }
            waitForIdle(); screenshot("progress-shapes")
        }
    }

    private fun androidx.compose.ui.graphics.drawscope.DrawScope.bar(s: ProgressStyle, shown: Float, ticks: List<Float> = emptyList(), markers: List<ScrubMarker> = emptyList(), buffered: Float? = null, bold: Float = 1f) =
        drawProgress(s, shown, listOf(Color(0xFFE5392F), Color(0xFFE5392F)), Color.Black, Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.3f), Color.White, buffered = buffered, markers = markers, ticks = ticks, wavePhase = 1.3f, boldScale = bold, grow = if (bold > 1f) 1.35f else 1f)
}
