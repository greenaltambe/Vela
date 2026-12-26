@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HistoryMergeUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))
    private fun reads(h: List<VideoSummary>?) = object : AccountReads {
        override suspend fun recommended(): List<VideoSummary>? = null
        override suspend fun playlists(): List<AccountPlaylist>? = null
        override suspend fun playlistVideos(playlistId: String): List<VideoSummary>? = null
        override suspend fun history() = h
    }

    @Test fun accountHistoryStandsAmongThisDevicesWithoutDuplicates() = runDesktopComposeUiTest(800, 1000) {
        // The harness has FakeData.videos[0..4] watched on this device (as the local account); the signed-in Google account sees the same local history table? No: history is per account, so give this account the same videos.
        val f = buildFixture(withDownloads = false, reads = reads(listOf(FakeData.videos[8], FakeData.videos[9])))
        val g = f.services.accounts.addGoogle(GoogleIdentity("P", "p@example.com", null, "UC1"), jar)
        val h = com.greenaltambe.vela.data.SqlDelightWatchHistoryRepository(f.services.database)
        val id = h.begin(g.id, FakeData.videos[9].id, "UC", "Seen here too", kotlin.time.Clock.System.now(), 1, 1, 1); h.update(id, kotlin.time.Clock.System.now(), 1, 1, 1)
        f.navigator.selectTab(Route.Library); f.navigator.push(Route.History)
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("library.menu").performClick(); waitForIdle(); onNodeWithTag("history.loadAccount").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("Watched on YouTube").assertIsDisplayed() }.isSuccess }
        assertEquals(2, onAllNodesWithTag("history.row").fetchSemanticsNodes().size, "one row each, the video of both only once")
        onNodeWithText("2 videos").assertIsDisplayed()
        onNodeWithText("2 on your account, 1 also watched here.").assertIsDisplayed()
    }

    @Test fun aFailedAccountReadSaysSoAndKeepsTheLocalList() = runDesktopComposeUiTest(800, 1000) {
        val f = buildFixture(withDownloads = false, reads = reads(null))
        f.services.accounts.addGoogle(GoogleIdentity("P", "p@example.com", null, "UC1"), jar)
        f.navigator.selectTab(Route.Library); f.navigator.push(Route.History)
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("library.menu").performClick(); waitForIdle(); onNodeWithTag("history.loadAccount").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("Could not read your YouTube history right now.").assertIsDisplayed() }.isSuccess }
    }

    /** Reads the account's one video, then removes it from its row's menu. */
    private fun ComposeUiTest.removeTheAccountsVideo(f: Fixture) {
        f.services.accounts.addGoogle(GoogleIdentity("P", "p@example.com", null, "UC1"), jar)
        f.navigator.selectTab(Route.Library); f.navigator.push(Route.History)
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("library.menu").performClick(); waitForIdle(); onNodeWithTag("history.loadAccount").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("Watched on YouTube").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("history.rowMenu", useUnmergedTree = true).performClick(); waitForIdle()
        onNodeWithTag("video.menu.removeHistory").performScrollTo().performClick(); waitForIdle()
        onNodeWithText("Removed from history, also on YouTube").assertExists()
    }

    @Test fun removingARowRemovesItOnYouTubeOnceUndoHasHadItsTime() = runDesktopComposeUiTest(800, 1000) {
        val actions = RecordingActions()
        val f = buildFixture(withDownloads = false, reads = reads(listOf(FakeData.videos[8])), actions = actions)
        removeTheAccountsVideo(f)
        assertTrue(actions.calls.isEmpty(), "YouTube has no undo, so it is not told yet")
        mainClock.advanceTimeBy(6_000)
        waitUntil(timeoutMillis = 10_000) { actions.calls.isNotEmpty() }
        assertEquals(listOf("unwatch ${FakeData.videos[8].id}"), actions.calls.toList())
        assertEquals(0, onAllNodesWithTag("history.row").fetchSemanticsNodes().size)
    }

    @Test fun undoKeepsTheRowAndYouTubeIsNeverTold() = runDesktopComposeUiTest(800, 1000) {
        val actions = RecordingActions()
        val f = buildFixture(withDownloads = false, reads = reads(listOf(FakeData.videos[8])), actions = actions)
        removeTheAccountsVideo(f)
        onNodeWithTag("undo.action").performClick(); mainClock.advanceTimeBy(8_000); waitForIdle(); Thread.sleep(500)
        assertTrue(actions.calls.isEmpty()); onNodeWithText("Watched on YouTube").assertExists()
    }
}
