@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalPlayerLevels
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import com.greenaltambe.vela.ui.platform.PlayerLevels
import com.greenaltambe.vela.ui.platform.WindowControls
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The fullscreen brightness / volume swipes follow their two settings, and a side switched off leaves the swipe to the page (swipe down leaves fullscreen). */
class SwipeLevelsSettingUiTest {
    private class Levels : PlayerLevels {
        override var brightness = 0.5f
        override var volume = 0.5f
        var systemBrightness = 0
        override fun useSystemBrightness() { systemBrightness++ }
    }

    /** Stays in fullscreen (as PlayerPolishTest's); counts the requests to leave once the page is open ([armed]). */
    private class Fullscreen : WindowControls {
        var armed = false
        var left = 0
        override val isFullscreen = true
        override fun toggleFullscreen() { if (armed) left++ }
    }

    private fun ComposeUiTest.open(f: Fixture, levels: Levels, window: Fullscreen) {
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { CompositionLocalProvider(LocalWindowControls provides window, LocalPlayerLevels provides levels) { AppUnderTest(f) } }
        waitForIdle(); mainClock.advanceTimeBy(800); waitForIdle()
        mainClock.advanceTimeBy(6000); waitForIdle()   // the controls hide while playing: a swipe on the bare picture
        onNodeWithTag("player.playPause").assertDoesNotExist()
        window.armed = true
    }

    private fun ComposeUiTest.swipeUp(xFraction: Float) = onNodeWithTag("player.surface").performTouchInput {
        val x = width * xFraction
        down(Offset(x, height * 0.8f)); moveTo(Offset(x, height * 0.6f)); moveTo(Offset(x, height * 0.4f)); up()
    }

    private fun run(brightnessOn: Boolean, volumeOn: Boolean, check: (Levels) -> Unit) = runDesktopComposeUiTest(800, 400) {
        val f = buildFixture(withDownloads = false)
        f.settings.set(Settings.swipeBrightness, brightnessOn); f.settings.set(Settings.swipeVolume, volumeOn)
        val levels = Levels(); val window = Fullscreen()
        open(f, levels, window)
        swipeUp(0.1f); waitForIdle(); mainClock.advanceTimeBy(1200); waitForIdle()
        swipeUp(0.9f); waitForIdle(); mainClock.advanceTimeBy(1200); waitForIdle()
        check(levels)
        assertEquals(0, window.left, "an upward swipe never leaves fullscreen")
        f.dir.deleteRecursively()
    }

    @Test fun bothOnByDefaultChangeBrightnessAndVolume() = runDesktopComposeUiTest(800, 400) {
        val f = buildFixture(withDownloads = false)
        assertTrue(f.settings.resolve(Settings.swipeBrightness)); assertTrue(f.settings.resolve(Settings.swipeVolume))
        val levels = Levels(); open(f, levels, Fullscreen())
        swipeUp(0.1f); waitForIdle(); mainClock.advanceTimeBy(1200); waitForIdle()
        swipeUp(0.9f); waitForIdle()
        assertTrue(levels.brightness > 0.5f, "brightness ${levels.brightness}"); assertTrue(levels.volume > 0.5f, "volume ${levels.volume}")
        f.dir.deleteRecursively()
    }

    @Test fun brightnessOffLeavesBrightnessAloneButVolumeStillWorks() = run(brightnessOn = false, volumeOn = true) {
        assertEquals(0.5f, it.brightness); assertEquals(0, it.systemBrightness); assertTrue(it.volume > 0.5f, "volume ${it.volume}")
    }

    @Test fun volumeOffLeavesVolumeAloneButBrightnessStillWorks() = run(brightnessOn = true, volumeOn = false) {
        assertEquals(0.5f, it.volume); assertTrue(it.brightness > 0.5f, "brightness ${it.brightness}")
    }

    @Test fun bothOffChangeNothing() = run(brightnessOn = false, volumeOn = false) {
        assertEquals(0.5f, it.brightness); assertEquals(0.5f, it.volume); assertEquals(0, it.systemBrightness)
    }

    @Test fun aSwipeDownOnASideThatIsOffLeavesFullscreenLikeTheMiddle() = runDesktopComposeUiTest(800, 400) {
        val f = buildFixture(withDownloads = false)
        f.settings.set(Settings.swipeBrightness, false)
        val levels = Levels(); val window = Fullscreen()
        open(f, levels, window)
        onNodeWithTag("player.surface").performTouchInput {
            val x = width * 0.1f
            down(Offset(x, height * 0.1f)); moveTo(Offset(x, height * 0.3f)); moveTo(Offset(x, height * 0.6f)); moveTo(Offset(x, height * 0.9f)); up()
        }
        waitForIdle(); mainClock.advanceTimeBy(1500); waitForIdle()
        assertEquals(0.5f, levels.brightness)
        assertEquals(1, window.left, "the swipe down went to the page and left fullscreen")
        f.dir.deleteRecursively()
    }
}
