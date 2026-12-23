@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.ColorPalette
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.theme.OpenWaterColorSchemes
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContinueWatchingUiTest {
    /** Open water's main colour is white or black; watched progress on a History row is red all the same, as on the cards. */
    @Test fun historyRowsShowWatchedProgressInTheSeekColour() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(dark = true, withDownloads = false)
        f.services.settings.set(LookSettings.colorScheme, ColorPalette.OPEN_WATER)
        setContent { AppUnderTest(f) }; waitForIdle()
        f.navigator.push(Route.History); waitForIdle()
        fun redPixels(): Int {
            val map = onAllNodesWithTag("card.thumbnail", useUnmergedTree = true)[0].captureToImage().toPixelMap()
            return (0 until map.width).count { x -> map[x, map.height - 2] == OpenWaterColorSchemes.ProgressRed }
        }
        waitUntil(timeoutMillis = 5_000) { redPixels() > 0 }
        screenshot("history-progress")
    }

    @Test fun aBlockedChannelLeavesTheShelf() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        val shelf = { f.services.history.continueWatching() }
        val first = shelf().first()
        fun cards() = onAllNodes(hasText(first.title, substring = true) and hasAnyAncestor(hasTestTag("home.continueWatching.item")), useUnmergedTree = true).fetchSemanticsNodes().size
        assertTrue(cards() > 0)
        f.services.blocklist.blockChannel(first.channelId, "Blocked"); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { cards() == 0 }
    }

    @Test fun aCardsMenuRemovesTheVideoFromTheWatchHistory() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        val first = f.services.history.continueWatching().first().videoId
        onAllNodes(hasTestTag("video.menu") and hasAnyAncestor(hasTestTag("home.continueWatching.item")), useUnmergedTree = true)[0].performClick(); waitForIdle()
        onNodeWithTag("video.menu.removeContinue").assertExists()
        onNodeWithTag("video.menu.removeHistory").performScrollTo().performClick(); waitForIdle()
        assertTrue(f.services.history.recent().none { it.videoId == first }, "gone from the history")
        assertFalse(f.services.history.continueWatching().any { it.videoId == first })
    }
}
