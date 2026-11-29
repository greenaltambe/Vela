@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.data.SqlDelightWatchHistoryRepository
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/** With translucent bars, the pages with a header of their own (a collapsing title, a search field) run under it and still start below it. */
class FrostedHeadersUiTest {
    private fun ComposeUiTest.bounds(tag: String): Rect = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun ComposeUiTest.count(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size
    private fun ComposeUiTest.rows(list: String) = onNodeWithTag(list, useUnmergedTree = true).onChildren().fetchSemanticsNodes().map { it.boundsInRoot }.filterNot { it.isEmpty }
    private fun ComposeUiTest.up(list: String) { onNodeWithTag(list, useUnmergedTree = true).performTouchInput { swipe(Offset(centerX, height * 0.8f), Offset(centerX, height * 0.4f), 600) }; waitForIdle() }
    private fun ComposeUiTest.down(list: String) { onNodeWithTag(list, useUnmergedTree = true).performTouchInput { swipe(Offset(centerX, height * 0.3f), Offset(centerX, height * 0.9f), 600) }; waitForIdle() }

    private fun DesktopComposeUiTest.checkHeader(f: Fixture, route: Route, list: String, name: String, collapses: Boolean = true) {
        f.settings.set(LookSettings.translucentNavBar, false)
        f.navigator.selectTab(Route.Library); f.navigator.push(route); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { count(list) == 1 }
        assertEquals(0, count("page.top"), "$name, solid: no blurred strip")
        val solidFirst = rows(list).minOf { it.top }
        f.settings.set(LookSettings.translucentNavBar, true); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { count(list) == 1 && count("page.top") == 1 }
        val header = bounds("page.top")
        assertTrue(bounds(list).top <= header.top + 1f, "$name: the list starts under the header (${bounds(list).top})")
        val first = rows(list).minOf { it.top }
        // Material reports a progress bar (Downloads' first row) as a few pixels taller than it is drawn.
        assertTrue(first >= header.bottom - 3f, "$name: the first row starts at $first, below the header at ${header.bottom}")
        assertTrue(kotlin.math.abs(first - solidFirst) <= 2f, "$name: and where it does with solid bars ($first against $solidFirst)")
        screenshot("header-$name")
        if (!collapses) return
        up(list); up(list)
        val small = bounds("page.top")
        assertTrue(small.bottom < header.bottom - 20f, "$name: the title collapsed (${small.bottom} from ${header.bottom})")
        screenshot("header-$name-scrolled")
        repeat(5) { down(list) }
        assertTrue(kotlin.math.abs(bounds("page.top").bottom - header.bottom) <= 1f, "$name: and opens again")
        assertTrue(kotlin.math.abs(rows(list).minOf { it.top } - first) <= 2f, "$name: back where it started")
    }

    private fun Fixture.longHistory() {
        val history = SqlDelightWatchHistoryRepository(services.database)
        val now = Clock.System.now()
        for (day in 0 until 3) repeat(10) { n ->
            val at = now - day.days - n.minutes
            val v = FakeData.videos[n % FakeData.videos.size]
            val id = history.begin("local", "d$day-$n", v.channelId, "Day $day video $n", at, 1_000, 600_000, 1_000)
            history.update(id, at, 1_000, 600_000, 1_000)
        }
    }

    @Test fun settingsAndItsPages() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        checkHeader(f, Route.Settings, "settings.list", "settings")
        checkHeader(f, Route.CustomizePage("navigation"), "customize.page.navigation", "customize-navigation", collapses = false)
        checkHeader(f, Route.Customize, "customize.list", "customize", collapses = false)
    }

    @Test fun historyAPlaylistAndDownloads() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture()
        f.longHistory()
        val playlist = kotlinx.coroutines.runBlocking {
            f.services.playlistService.create("Long one", false)
            val id = f.services.playlists.all().first { it.name == "Long one" }.id
            f.services.playlistService.add(id, FakeData.videos)
            id
        }
        setContent { AppUnderTest(f) }; waitForIdle()
        checkHeader(f, Route.History, "history.list", "history")
        checkHeader(f, Route.Playlist(playlist), "playlist.list", "playlist")
        checkHeader(f, Route.Downloads, "downloads.list", "downloads", collapses = false)
    }

    @Test fun searchKeepsItsFieldAndKindsOverTheResults() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        repeat(20) { f.services.searchHistory.add("something $it", kotlin.time.Instant.fromEpochMilliseconds(it.toLong())) }
        setContent { AppUnderTest(f) }; waitForIdle()
        checkHeader(f, Route.Search(), "search.list", "search-start", collapses = false)
        checkHeader(f, Route.Search("kotlin"), "search.list", "search-results", collapses = false)
        up("search.list")
        screenshot("header-search-results-scrolled")
    }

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
