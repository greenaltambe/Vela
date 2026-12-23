@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.core.settings.*
import com.greenaltambe.vela.ui.look.ComponentIds
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The line beside the side bar and the one under the top bar and Home's chips: one colour and one width, in every theme and at every display scale. */
class EdgeLinesUiTest {
    private fun apart(a: Color, b: Color) = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))

    /** The pixels that stand out from [ground], which is the first of them. */
    private fun line(pixels: List<Color>): List<Color> = pixels.filter { apart(it, pixels.first()) > 0.02f }

    private fun lines(palette: ColorPalette, dark: Boolean, black: Boolean, seeThrough: Boolean, scale: Float) = runDesktopComposeUiTest((1280 * scale).toInt(), (800 * scale).toInt()) {
        val name = "${palette.name.lowercase()}-${if (black) "black" else if (dark) "dark" else "light"}-${if (seeThrough) "translucent" else "solid"}-$scale"
        val f = buildFixture(dark = dark, withDownloads = false)
        f.settings.set(LookSettings.colorScheme, palette); f.settings.set(LookSettings.amoled, black); f.settings.set(LookSettings.translucentNavBar, seeThrough)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.DESKTOP, LocalDensity provides Density(scale)) { AppUnderTest(f) } }
        waitForIdle(); mainClock.advanceTimeBy(2_000); waitForIdle()
        screenshot("lines/$name")
        fun box(tag: String): Rect = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.minBy { it.top }
        val map = onAllNodes(isRoot()).onLast().captureToImage().toPixelMap()
        val rail = box(ComponentIds.SIDE_RAIL); val strip = box(if (seeThrough) "shell.top" else "topbar")
        val reach = (4 * scale).roundToInt()
        val beside = line((-reach..reach).map { map[rail.right.roundToInt() + it, (700 * scale).toInt()] })
        val under = line((-reach..reach).map { map[(rail.right + 8 * scale).toInt(), strip.bottom.roundToInt() + it] })
        val width = scale.roundToInt()
        assertEquals(width, beside.size, "$name: the width of the side bar's line, $beside"); assertEquals(width, under.size, "$name: the width of the top line, $under")
        assertTrue(apart(beside.first(), under.first()) <= 0.02f, "$name: the side bar's line is ${beside.first()} and the top one ${under.first()}")
        assertTrue((beside + under).all { apart(it, beside.first()) <= 0.02f }, "$name: no pixel is half a line: $beside $under")
        f.dir.deleteRecursively()
    }

    @Test fun theLinesMatchInEveryTheme() {
        for (palette in listOf(ColorPalette.SAKURA, ColorPalette.OPEN_WATER, ColorPalette.YOUTUBE)) for ((dark, black) in listOf(false to false, true to false, true to true)) for (seeThrough in listOf(true, false)) lines(palette, dark, black, seeThrough, 1f)
    }

    @Test fun theLinesMatchAtEveryDisplayScale() { for (scale in listOf(1.25f, 1.5f, 1.75f, 2f)) for (seeThrough in listOf(true, false)) lines(ColorPalette.SAKURA, dark = true, black = false, seeThrough, scale) }
}
