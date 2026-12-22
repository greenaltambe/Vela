@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** With translucent bars: History's floating day and a playlist's side column, below a header of their own. FrostedPagesUiTest checks where such pages start and end. */
class FrostedHeadersUiTest {
    private fun ComposeUiTest.bounds(tag: String): Rect = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun ComposeUiTest.count(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size
    private fun ComposeUiTest.rows(list: String) = onNodeWithTag(list, useUnmergedTree = true).onChildren().fetchSemanticsNodes().map { it.boundsInRoot }.filterNot { it.isEmpty }
    private fun ComposeUiTest.up(list: String) { onNodeWithTag(list, useUnmergedTree = true).performTouchInput { swipe(Offset(centerX, height * 0.8f), Offset(centerX, height * 0.4f), 600) }; waitForIdle() }
    private fun ComposeUiTest.down(list: String) { onNodeWithTag(list, useUnmergedTree = true).performTouchInput { swipe(Offset(centerX, height * 0.3f), Offset(centerX, height * 0.9f), 600) }; waitForIdle() }

    @Test fun historysDayFloatsBelowTheBarOnceItsHeadingHasGone() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        f.longHistory()
        f.settings.set(LookSettings.translucentNavBar, true)
        f.navigator.selectTab(Route.Library); f.navigator.push(Route.History)
        setContent { AppUnderTest(f) }
        waitUntil(timeoutMillis = 5_000) { count("history.row") > 0 }
        waitForIdle()
        assertEquals(0, count("list.heading"), "at the top the list's own heading shows")
        up("history.list"); up("history.list")
        assertEquals(1, count("list.heading"))
        assertTrue(bounds("list.heading").top >= bounds("page.top").bottom - 1f, "below the bar")
        onNode(hasText("Today") and hasAnyAncestor(hasTestTag("list.heading")), useUnmergedTree = true).assertExists()
        screenshot("header-history-heading")
        // Far enough on, it names a later day.
        repeat(5) { up("history.list") }
        onAllNodes(hasText("Today") and hasAnyAncestor(hasTestTag("list.heading")), useUnmergedTree = true).assertCountEquals(0)
        assertEquals(1, count("list.heading"))
        repeat(20) { down("history.list") }
        assertEquals(0, count("list.heading"))
    }

    @Test fun onAWideWindowAPlaylistsSideColumnStartsBelowTheBar() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false)
        f.settings.set(LookSettings.translucentNavBar, true)
        val playlist = f.services.playlists.all().first { it.itemCount > 0 }.id
        f.navigator.selectTab(Route.Library); f.navigator.push(Route.Playlist(playlist))
        setContent { AppUnderTest(f) }
        waitUntil(timeoutMillis = 5_000) { count("playlist.side") == 1 }
        waitForIdle()
        assertTrue(onNodeWithTag("playlist.side", useUnmergedTree = true).onChildren().fetchSemanticsNodes().map { it.boundsInRoot }.filterNot { it.isEmpty }.minOf { it.top } >= bounds("page.top").bottom - 1f)
        screenshot("header-playlist-wide")
    }
}
