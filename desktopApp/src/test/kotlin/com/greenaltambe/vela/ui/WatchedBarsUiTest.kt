@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertTrue

/**
 * Watched progress on thumbnails everywhere (report 243). The harness has FakeData.videos[0..4] partly watched; every list that shows them
 * must draw the bar, and a list kept in the back stack must show the progress of a video watched since.
 */
class WatchedBarsUiTest {
    /** Bars inside the list tagged [list] only: Home under the page, or the video page in the mini player, have bars of their own. */
    private fun ComposeUiTest.bars(list: String): Int =
        onAllNodes(hasTestTag("card.watched") and hasAnyAncestor(hasTestTag(list)), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test fun relatedVideosShowWatchedProgress() = runDesktopComposeUiTest(1400, 1000) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Video(FakeData.videos[5]))
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(2_000); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { bars("video.side") > 0 }
    }

    @Test fun channelTabsShowWatchedProgress() = runDesktopComposeUiTest(1280, 1000) {
        val x = object : Extractor by FakeExtractor() {
            override val capabilities = ExtractorCapabilities(channelTabs = true, channelTabFilters = true)
            override suspend fun channelLanding(channelId: String) = ExtractorResult.Success(ChannelLanding(
                ChannelPage(channelId, "Some Channel", subscriberCount = 1000),
                listOf(ChannelTab(ChannelTabKind.VIDEOS, "Videos", selected = true)),
                ChannelTabPage(FakeData.videos.take(4).map { ChannelItem.Video(it) })))
            override suspend fun channelTab(channelId: String, tab: ChannelTab, filterOption: ChannelFilterOption?, continuation: String?) =
                ExtractorResult.Success(ChannelTabPage(FakeData.videos.take(4).map { ChannelItem.Video(it) }))
        }
        val f = buildFixture(withDownloads = false, extractorOverride = x)
        f.navigator.push(Route.Channel("UC_X", "Some Channel"))
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1_500); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { bars("channel.list") >= 3 }
    }

    @Test fun aListShowsTheProgressOfAVideoWatchedSince() = runDesktopComposeUiTest(1280, 1000) {
        val x = object : Extractor by FakeExtractor() {
            override suspend fun search(query: String, continuation: String?) = ExtractorResult.Success(Page(listOf(FakeData.videos[6]), null))
        }
        val f = buildFixture(withDownloads = false, extractorOverride = x)
        f.navigator.push(Route.Search("anything"))
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1_500); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(FakeData.videos[6].title, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(bars("search.list") == 0, "not watched yet")
        // Watch it for a while, then minimise: the search page underneath now shows how far it got.
        f.navigator.replaceWithVideo(FakeData.videos[6]); waitForIdle()
        mainClock.advanceTimeBy(2_000); waitForIdle()
        f.controller.play(); f.controller.seekTo(120_000); waitForIdle()
        mainClock.advanceTimeBy(20_000); waitForIdle()
        f.services.player!!.session.pause(); waitForIdle()
        onRoot().performKeyInput { keyDown(androidx.compose.ui.input.key.Key.CtrlLeft); pressKey(androidx.compose.ui.input.key.Key.M); keyUp(androidx.compose.ui.input.key.Key.CtrlLeft) }
        waitForIdle(); mainClock.advanceTimeBy(1_500); waitForIdle()
        waitUntil("a bar on the search result; progress ${f.services.history.progress()[FakeData.videos[6].id]} writes ${f.services.player!!.session.historyWrites.value} route ${f.navigator.current} playing ${f.services.player!!.session.media.value?.videoId} state ${f.controller.state.value}", 5_000) { bars("search.list") > 0 }
    }

    /** A search page that stays open, with a video that was never watched. */
    private fun ComposeUiTest.openSearch(f: Fixture) {
        f.navigator.push(Route.Search("anything"))
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1_500); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { shown() }
        assertTrue(bars("search.list") == 0, "not watched yet")
    }
    private fun ComposeUiTest.shown() = onAllNodes(hasText(FakeData.videos[6].title, substring = true) and hasAnyAncestor(hasTestTag("search.list")), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun oneResult() = object : Extractor by FakeExtractor() {
        override suspend fun search(query: String, continuation: String?) = ExtractorResult.Success(Page(listOf(FakeData.videos[6]), null))
    }

    @Test fun anOpenListFollowsMarkAsWatchedAndItsUndo() = runDesktopComposeUiTest(1280, 1000) {
        val f = buildFixture(withDownloads = false, extractorOverride = oneResult()); openSearch(f)
        val v = FakeData.videos[6]
        val undo = f.services.history.markWatched(v.id, v.channelId, v.title, 600_000, f.services.clock.now())
        waitUntil("a bar at once", timeoutMillis = 5_000) { bars("search.list") == 1 }
        undo()
        waitUntil("no bar after Undo", timeoutMillis = 5_000) { bars("search.list") == 0 }
        f.services.settings.set(com.greenaltambe.vela.core.settings.Settings.hideWatched, true); waitForIdle()
        f.services.history.markWatched(v.id, v.channelId, v.title, 600_000, f.services.clock.now())
        waitUntil("hidden at once with Hide watched videos", timeoutMillis = 5_000) { !shown() }
    }

    @Test fun anOpenListFollowsTheAccountsHistory() = runDesktopComposeUiTest(1280, 1000) {
        val f = buildFixture(withDownloads = false, extractorOverride = oneResult())
        f.services.accounts.addGoogle(com.greenaltambe.vela.auth.GoogleIdentity("P", "p@example.com", null, "UC1"), com.greenaltambe.vela.auth.CookieJar(listOf(com.greenaltambe.vela.auth.Cookie("SID", "s", ".google.com"))))
        openSearch(f)
        val v = FakeData.videos[6]
        f.services.accountWatched.upsert(com.greenaltambe.vela.data.AccountWatchedEntry(v.id, v.title, v.channelId, 55, f.services.clock.now()))
        waitUntil("a bar from YouTube's history", timeoutMillis = 5_000) { bars("search.list") == 1 }
    }
}
