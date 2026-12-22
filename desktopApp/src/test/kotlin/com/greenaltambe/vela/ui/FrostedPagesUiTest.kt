@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.PlaylistContents
import com.greenaltambe.vela.extractor.PlaylistDetails
import com.greenaltambe.vela.extractor.chain.AttemptOutcome
import com.greenaltambe.vela.extractor.chain.TierAttempt
import com.greenaltambe.vela.extractor.chain.TierId
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/**
 * With translucent bars on, pages run under the bars, and what they start and end with can still be scrolled clear of them. The pages under the app's top bar
 * are checked at both ends; the pages with a header of their own at the bottom bar and, where [Header] says so, at that header too.
 */
class FrostedPagesUiTest {
    private class OnePlaylist(val inner: Extractor) : Extractor by inner {
        override suspend fun playlistPage(playlistId: String, continuation: String?): ExtractorResult<PlaylistContents> =
            ExtractorResult.Success(PlaylistContents(PlaylistDetails(playlistId, "The Rust Lang Book", "A channel", "UCowner"), FakeData.videos, null))
    }

    private fun ComposeUiTest.bounds(tag: String): Rect = onNode(hasTestTag(tag) and !hasAnyAncestor(hasTestTag("customize.nav.preview")), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    /** What shows in [list]; a row with nothing in it (an empty line of text) has no place of its own and is left out. */
    private fun ComposeUiTest.rows(list: String) = onNodeWithTag(list, useUnmergedTree = true).onChildren().fetchSemanticsNodes().map { it.boundsInRoot }.filterNot { it.isEmpty }
    /** The app's own bar, floating, over the page and see-through. */
    private fun Fixture.seeThrough() { settings.set(LookSettings.bottomBar, com.greenaltambe.vela.core.settings.BottomBarStyle.FLOATING); settings.set(LookSettings.showNavLabels, false); settings.set(LookSettings.translucentNavBar, true) }
    private fun ComposeUiTest.present(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun check(route: Route, list: String, name: String, extractor: Extractor? = null, prepare: (Fixture) -> Unit = {}) = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false, extractorOverride = extractor)
        prepare(f); f.fullBar()
        if (route == Route.Library) f.navigator.selectTab(route) else f.navigator.push(route)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 5_000) { present(list) }
        // Solid bars: the page sits between them.
        assertTrue(bounds(list).top >= bounds("topbar").bottom - 1f, "$name, solid: starts under the top bar")
        assertTrue(bounds(list).bottom <= bounds("component.bottom_nav").top + 1f, "$name, solid: ends above the bottom bar")
        f.seeThrough(); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { present(list) }
        val top = bounds("topbar"); val bottom = bounds("component.bottom_nav"); val page = bounds(list)
        assertTrue(page.top <= top.top + 1f, "$name: runs under the top bar (list ${page.top}, bar ${top.top})")
        assertTrue(page.bottom >= bottom.bottom - 1f, "$name: runs under the bottom bar (list ${page.bottom}, bar ends ${bottom.bottom})")
        // What the list starts with is below the top bar.
        val first = rows(list).minOf { it.top }
        assertTrue(first >= top.bottom - 1f, "$name: the first row starts at $first, below the top bar at ${top.bottom}")
        screenshot("frosted-$name")
        // Scrolled to the end, what the list ends with is above the bottom bar.
        repeat(8) { onNodeWithTag(list, useUnmergedTree = true).performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.2f) }; waitForIdle() }
        screenshot("frosted-$name-end")
        val last = rows(list).maxOf { it.bottom }
        assertTrue(last <= bounds("component.bottom_nav").top + 2f, "$name: the last row ends at $last, above the bar at ${bounds("component.bottom_nav").top}")
    }

    /** What to check at a page's own header: nothing, where the page starts, or also that the header keeps its height while the page scrolls. */
    private enum class Header { SKIP, START, SCROLL }

    private fun ComposeUiTest.drag(list: String, from: Float, to: Float) { onNodeWithTag(list, useUnmergedTree = true).performTouchInput { swipe(Offset(centerX, height * from), Offset(centerX, height * to), 600) }; waitForIdle() }

    private fun DesktopComposeUiTest.checkHeader(list: String, solidFirst: Float, scrolls: Boolean) {
        val header = bounds("page.top")
        assertTrue(bounds(list).top <= header.top + 1f, "$list: starts under the header (${bounds(list).top})")
        val first = rows(list).minOf { it.top }
        // Material reports a progress bar (Downloads' first row) as a few pixels taller than it is drawn.
        assertTrue(first >= header.bottom - 3f, "$list: the first row starts at $first, below the header at ${header.bottom}")
        assertTrue(kotlin.math.abs(first - solidFirst) <= 2f, "$list: and where it does with solid bars ($first against $solidFirst)")
        if (!scrolls) return
        repeat(2) { drag(list, 0.8f, 0.4f) }
        assertTrue(kotlin.math.abs(bounds("page.top").bottom - header.bottom) <= 1f, "$list: the bar keeps its one height while the page scrolls")
        repeat(5) { drag(list, 0.3f, 0.9f) }
        assertTrue(kotlin.math.abs(bounds("page.top").bottom - header.bottom) <= 1f, "$list: and on the way back")
        assertTrue(kotlin.math.abs(rows(list).minOf { it.top } - first) <= 2f, "$list: back where it started")
    }

    /** A page with its own header: only the bottom bar is the app's. */
    private fun DesktopComposeUiTest.checkPage(f: Fixture, route: Route, list: String, header: Header = Header.SKIP) {
        f.fullBar(); f.settings.set(LookSettings.translucentNavBar, false)
        f.navigator.selectTab(Route.Library); f.navigator.push(route); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { present(list) }
        assertTrue(bounds(list).bottom <= bounds("component.bottom_nav").top + 1f, "$list, solid: ends above the bottom bar")
        if (header != Header.SKIP) assertTrue(!present("page.top"), "$list, solid: no blurred strip")
        val solidFirst = if (header == Header.SKIP) 0f else rows(list).minOf { it.top }
        f.seeThrough(); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { present(list) && (header == Header.SKIP || present("page.top")) }
        if (header != Header.SKIP) checkHeader(list, solidFirst, scrolls = header == Header.SCROLL)
        assertTrue(bounds(list).bottom >= bounds("component.bottom_nav").bottom - 1f, "$list: runs under the bar (list ${bounds(list).bottom}, bar ends ${bounds("component.bottom_nav").bottom})")
        repeat(14) { onNodeWithTag(list, useUnmergedTree = true).performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.2f) }; waitForIdle() }
        screenshot("frosted-bottom-${list.replace('.', '-')}-${f.navigator.current::class.simpleName}")
        val last = rows(list).maxOfOrNull { it.bottom } ?: 0f
        assertTrue(last <= bounds("component.bottom_nav").top + 2f, "$list: the last row ends at $last, above the bar at ${bounds("component.bottom_nav").top}")
    }

    @Test fun settingsAndItsPagesRunUnderTheBars() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        for ((route, list) in listOf(
            Route.Settings to "settings.list", Route.SettingsPage("playback") to "settings.pageList", Route.Customize to "customize.list",
            Route.CustomizePage("icons") to "customize.page.icons", Route.CustomizePage("navigation") to "customize.page.navigation", Route.Accounts to "accounts.list",
            Route.AccountActivity to "activity.list", Route.Health to "health.list", Route.Backup to "backup.list", Route.Sync to "sync.list", Route.DownloadRules to "rules.list",
            Route.Blocklist to "blocklist.list", Route.Notifications to "notifications.list", Route.ManageSubscriptions to "subs.channels",
        )) checkPage(f, route, list, when (route) { Route.Settings -> Header.SCROLL; Route.Customize, Route.CustomizePage("navigation") -> Header.START; else -> Header.SKIP })
    }

    @Test fun historyDownloadsAndAPlaylistRunUnderTheBars() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture()
        f.longHistory()
        val playlist = kotlinx.coroutines.runBlocking {
            f.services.playlistService.create("Long one", false)
            val id = f.services.playlists.all().first { it.name == "Long one" }.id
            f.services.playlistService.add(id, FakeData.videos)
            id
        }
        setContent { AppUnderTest(f) }; waitForIdle()
        for ((route, list) in listOf(Route.History to "history.list", Route.Downloads to "downloads.list", Route.Playlist(playlist) to "playlist.list")) checkPage(f, route, list, if (route == Route.Downloads) Header.START else Header.SCROLL)
    }

    @Test fun searchAndAChannelRunUnderTheBars() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        repeat(20) { f.services.searchHistory.add("something $it", kotlin.time.Instant.fromEpochMilliseconds(it.toLong())) }
        setContent { AppUnderTest(f) }; waitForIdle()
        for ((route, list) in listOf(Route.Search() to "search.list", Route.Search("kotlin") to "search.list", Route.Channel("UC1", FakeData.longChannel) to "channel.list")) checkPage(f, route, list, if (route is Route.Search) Header.START else Header.SKIP)
    }

    @Test fun library() = check(Route.Library, "library.list", "library") { f -> repeat(8) { kotlinx.coroutines.runBlocking { f.services.playlistService.create("Playlist $it", false) } } }
    @Test fun aChannelsPlaylist() = check(Route.ChannelPlaylist("PL1", "The Rust Lang Book"), "channelPlaylist.list", "channel-playlist", extractor = OnePlaylist(FakeExtractor()))
    @Test fun aHomeShelf() = check(Route.HomeShelf("SUBSCRIPTIONS"), "home.shelfList.SUBSCRIPTIONS", "shelf")
    @Test fun diagnostics() = check(Route.Diagnostics, "diagnostics.list", "diagnostics") { f ->
        repeat(40) { f.services.log.record(TierAttempt("video $it", TierId.ANONYMOUS, AttemptOutcome.SUCCESS, null, "made up", 10.milliseconds, Instant.fromEpochMilliseconds(0))) }
    }
}
