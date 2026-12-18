@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import com.greenaltambe.vela.ui.platform.WindowControls
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A phone held sideways: a slim scrollable rail that keeps every tab in reach, and a video opens straight in fullscreen. */
class PhoneLandscapeUiTest {
    private class Win : WindowControls {
        var fullscreen = false; var toggles = 0
        override val isFullscreen get() = fullscreen
        override fun toggleFullscreen() { toggles++; fullscreen = !fullscreen }
    }

    @Test fun theSidewaysRailListsEveryTabWithoutAFoldButton() = runDesktopComposeUiTest(800, 360) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        val tabs = onAllNodes(hasTestTag("rail.tab.HOME") or hasTestTag("rail.tab.SHORTS") or hasTestTag("rail.tab.EXPLORE") or hasTestTag("rail.tab.LIBRARY") or hasTestTag("rail.tab.SUBSCRIPTIONS")).fetchSemanticsNodes()
        assertTrue(tabs.size >= 4, "tabs in the rail: ${tabs.size}")
        onNodeWithTag("rail.toggle").assertDoesNotExist()
        f.dir.deleteRecursively()
    }

    @Test fun aVideoOpenedWhileSidewaysGoesStraightToFullscreen() = runDesktopComposeUiTest(800, 360) {
        val f = buildFixture(withDownloads = false)
        val win = Win()
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { CompositionLocalProvider(LocalWindowControls provides win) { AppUnderTest(f) } }
        waitForIdle(); mainClock.advanceTimeBy(800); waitForIdle()
        assertEquals(1, win.toggles, "fullscreen was asked for once")
        f.dir.deleteRecursively()
    }

    @Test fun aVideoOpenedUprightStaysInline() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        val win = Win()
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { CompositionLocalProvider(LocalWindowControls provides win) { AppUnderTest(f) } }
        waitForIdle(); mainClock.advanceTimeBy(800); waitForIdle()
        assertEquals(0, win.toggles)
        f.dir.deleteRecursively()
    }
}
