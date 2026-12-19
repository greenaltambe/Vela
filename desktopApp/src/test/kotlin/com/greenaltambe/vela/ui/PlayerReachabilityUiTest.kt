@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import com.greenaltambe.vela.ui.platform.WindowControls
import org.junit.Test
import kotlin.test.assertTrue

/**
 * Every player setting can be reached in every mode (report 259): the gear is in the top bar with touch and in the bottom line with a mouse, with the same list, and
 * what is rarely changed is one step further, under More.
 */
class PlayerReachabilityUiTest {
    private class Win(override val isFullscreen: Boolean) : WindowControls { override fun toggleFullscreen() {} }

    private fun ComposeUiTest.show(f: Fixture, window: WindowControls?, desktop: Boolean) {
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { CompositionLocalProvider(LocalWindowControls provides window, LocalVelaPlatform provides (if (desktop) com.greenaltambe.vela.ui.platform.VelaPlatform.DESKTOP else com.greenaltambe.vela.ui.platform.VelaPlatform.ANDROID)) { AppUnderTest(f) } }
        waitForIdle(); mainClock.advanceTimeBy(800); waitForIdle()
    }

    private fun ComposeUiTest.has(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.press(tag: String) { onNodeWithTag(tag, useUnmergedTree = true).performClick(); waitForIdle(); mainClock.advanceTimeBy(500); waitForIdle() }

    private fun ComposeUiTest.gearHasEverything() {
        press("player.settings")
        for (row in listOf("quality", "speed", "captions", "sleep", "autoplay", "more")) assertTrue(has("player.settings.$row"), "gear row $row")
        press("player.settings.more")
        for (row in listOf("repeat", "captionStyle", "stats")) assertTrue(has("player.settings.$row"), "row $row under More")
        press("menu.back"); assertTrue(has("player.settings.quality"), "and back")
        press("player.settings.quality"); press("player.quality.720"); assertTrue(!has("player.settings.quality"), "a choice closes it")
    }

    private fun ComposeUiTest.onlyInTheGear(vararg tags: String) = tags.forEach { assertTrue(!has(it), "$it must only be in the gear") }

    private fun case(width: Int, height: Int, window: WindowControls?, desktop: Boolean, vararg buttons: String) = runDesktopComposeUiTest(width, height) {
        val f = buildFixture(withDownloads = false)
        show(f, window, desktop)
        for (b in buttons.toList() + listOf("player.playPause", "player.previous", "player.next", "player.time", "player.chapterTitle", "player.seek", "player.settings")) onNodeWithTag(b, useUnmergedTree = true).assertExists()
        onlyInTheGear("player.quality", "player.autoplay", "player.cast", "player.sleep-timer", "player.audio-track")
        gearHasEverything()
        f.dir.deleteRecursively()
    }

    @Test fun fullscreen() = case(800, 360, Win(true), false, "player.back", "player.comments", "player.speed", "player.fullscreen", "player.fullscreen-title")
    @Test fun desktopWindow() = case(1280, 720, Win(false), true, "player.mute", "player.volume", "player.speed", "player.wide", "player.fullscreen")
    @Test fun desktopFullscreen() = case(1280, 720, Win(true), true, "player.mute", "player.volume", "player.speed", "player.panel", "player.fullscreen", "player.fullscreen-title")
    @Test fun portrait() = case(400, 900, Win(false), false, "player.back", "player.fullscreen")
}
