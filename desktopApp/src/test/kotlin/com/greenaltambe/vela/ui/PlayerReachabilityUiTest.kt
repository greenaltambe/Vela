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
 * Every player setting can be reached in every mode (report 259): the gear is in the portrait top bar and in the bottom row of fullscreen and of the
 * desktop window, with the same list, and the buttons that have a shortcut (autoplay, captions, speed, quality) are also rows of it.
 */
class PlayerReachabilityUiTest {
    private class Win(override val isFullscreen: Boolean) : WindowControls { override fun toggleFullscreen() {} }

    private val settingsRows = listOf("quality", "speed", "autoplay", "repeat", "sleep", "captions", "stats")
    private val bottomShortcuts = listOf("player.mute", "player.autoplay", "player.captions", "player.speed", "player.quality", "player.settings", "player.fullscreen")

    private fun ComposeUiTest.show(f: Fixture, window: WindowControls?, desktop: Boolean) {
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { CompositionLocalProvider(LocalWindowControls provides window, LocalVelaPlatform provides (if (desktop) com.greenaltambe.vela.ui.platform.VelaPlatform.DESKTOP else com.greenaltambe.vela.ui.platform.VelaPlatform.ANDROID)) { AppUnderTest(f) } }
        waitForIdle(); mainClock.advanceTimeBy(800); waitForIdle()
    }

    private fun ComposeUiTest.gearHasEverything() {
        onNodeWithTag("player.settings").performClick(); waitForIdle(); mainClock.advanceTimeBy(500); waitForIdle()
        for (row in settingsRows) assertTrue(onAllNodesWithTag("player.settings.$row", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(), "gear row $row")
    }

    private fun ComposeUiTest.noRowButtonsFor(vararg tags: String) = tags.forEach { assertTrue(onAllNodesWithTag(it, useUnmergedTree = true).fetchSemanticsNodes().isEmpty(), "$it must only be in the gear") }

    @Test fun fullscreenHasTheShortcutsAndTheGear() = runDesktopComposeUiTest(800, 360) {
        val f = buildFixture(withDownloads = false)
        show(f, Win(true), desktop = false)
        bottomShortcuts.forEach { onNodeWithTag(it).assertExists() }
        noRowButtonsFor("player.cast", "player.audio-track", "player.sleep-timer")
        gearHasEverything()
        f.dir.deleteRecursively()
    }

    @Test fun desktopWindowHasTheShortcutsAndTheGear() = runDesktopComposeUiTest(1280, 720) {
        val f = buildFixture(withDownloads = false)
        show(f, Win(false), desktop = true)
        bottomShortcuts.forEach { onNodeWithTag(it).assertExists() }
        noRowButtonsFor("player.cast", "player.audio-track", "player.sleep-timer")
        gearHasEverything()
        f.dir.deleteRecursively()
    }

    @Test fun portraitHasCaptionsAndTheGearOnly() = runDesktopComposeUiTest(400, 900) {
        val f = buildFixture(withDownloads = false)
        show(f, null, desktop = false)
        listOf("player.back", "player.captions", "player.settings").forEach { onNodeWithTag(it).assertExists() }
        noRowButtonsFor("player.cast", "player.quality", "player.speed", "player.autoplay")
        gearHasEverything()
        f.dir.deleteRecursively()
    }
}
