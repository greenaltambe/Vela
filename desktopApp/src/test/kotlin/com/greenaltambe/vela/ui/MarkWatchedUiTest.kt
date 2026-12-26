@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.auth.*
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** "Mark as watched" in a card's menu: the history at once, the account only once Undo has had its time, and nothing at all after Undo. */
class MarkWatchedUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))
    private val identity = GoogleIdentity("Test Person", "test.person@example.com", null, "UCtest")

    private class Recording : RecordingActions()

    /** Signing in makes the account's own (empty) history the active one: give it a half-watched video for Continue watching. */
    private fun signIn(f: Fixture) {
        f.services.accounts.addGoogle(identity, jar)
        val v = FakeData.videos[1]
        com.greenaltambe.vela.data.SqlDelightWatchHistoryRepository(f.services.database)
            .begin(f.services.accounts.active.value.id, v.id, v.channelId, v.title, f.services.clock.now(), 60_000, 600_000, 60_000)
    }

    private fun ComposeUiTest.markFirstContinueWatching(f: Fixture): String {
        val first = f.services.history.continueWatching().first().videoId
        onAllNodes(hasTestTag("video.menu") and hasAnyAncestor(hasTestTag("home.continueWatching.item")), useUnmergedTree = true)[0].performClick(); waitForIdle()
        onNodeWithTag("video.menu.markWatched").performScrollTo().performClick(); waitForIdle()
        return first
    }

    @Test fun signedInItMarksTheHistoryAtOnceAndTellsTheAccountAfterTheUndoWindow() = runDesktopComposeUiTest(400, 800) {
        val actions = Recording()
        val f = buildFixture(withDownloads = false, actions = actions)
        signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        val first = markFirstContinueWatching(f)
        assertEquals(100, f.services.history.watchedPercents()[first], "watched to the end in this device's history")
        assertFalse(f.services.history.continueWatching().any { it.videoId == first }, "off Continue watching")
        onNodeWithText("Marked as watched, also on YouTube").assertExists()
        assertTrue(actions.calls.isEmpty(), "the account is not told while Undo is still offered")
        val end = System.currentTimeMillis() + 10_000
        while (actions.calls.isEmpty() && System.currentTimeMillis() < end) Thread.sleep(100)
        assertEquals(listOf("watched $first"), actions.calls.toList())
    }

    @Test fun undoTakesTheMarkBackAndTheAccountIsNeverTold() = runDesktopComposeUiTest(400, 800) {
        val actions = Recording()
        val f = buildFixture(withDownloads = false, actions = actions)
        signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        val before = f.services.history.watchedPercents()
        val first = markFirstContinueWatching(f)
        onNodeWithTag("undo.action").performClick(); waitForIdle()
        assertEquals(before[first], f.services.history.watchedPercents()[first], "the earlier progress is back")
        Thread.sleep(com.greenaltambe.vela.ui.screens.MARK_WATCHED_UNDO_MS + 1_000)
        assertTrue(actions.calls.isEmpty(), "nothing was sent: ${actions.calls}")
    }

    @Test fun signedOutOnlyTheHistoryIsMarked() = runDesktopComposeUiTest(400, 800) {
        val actions = Recording()
        val f = buildFixture(withDownloads = false, actions = actions) // the local account only
        setContent { AppUnderTest(f) }; waitForIdle()
        val first = markFirstContinueWatching(f)
        assertEquals(100, f.services.history.watchedPercents()[first])
        onNodeWithText("Marked as watched").assertExists()
    }

    // ---- "Not interested" and removing from Continue watching ----

    private fun suggesting(vararg v: com.greenaltambe.vela.extractor.VideoSummary) = object : AccountReads {
        override suspend fun recommended() = v.toList()
        override suspend fun playlists(): List<AccountPlaylist>? = null
        override suspend fun playlistVideos(playlistId: String) = null
    }
    private val suggestion = com.greenaltambe.vela.extractor.VideoSummary("rec1", "A recommended one", "UCr", "Rec Channel", notInterestedToken = "tok")

    private fun ComposeUiTest.sendAwayTheSuggestion(f: Fixture) {
        f.services.accounts.addGoogle(identity, jar)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("A recommended one").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); waitForIdle()
        onNodeWithTag("video.menu.notInterested").performScrollTo().performClick(); waitForIdle()
        assertEquals(0, onAllNodesWithText("A recommended one").fetchSemanticsNodes().size, "gone from Home at once")
    }

    @Test fun removingFromContinueWatchingReachesYouTubeWhenItsHistoryIsKeptHere() = runDesktopComposeUiTest(400, 800) {
        val actions = Recording()
        val f = buildFixture(withDownloads = false, actions = actions, reads = object : AccountReads by suggesting() { override suspend fun historyPage(continuation: String?) = HistoryPage(listOf(FakeData.videos[1]), null) })
        signIn(f)
        kotlinx.coroutines.runBlocking { kotlin.test.assertIs<HistorySyncStatus.Done>(f.services.accountHistory.sync()) }
        setContent { AppUnderTest(f) }; waitForIdle()
        val first = f.services.history.continueWatching().first().videoId
        onAllNodes(hasTestTag("video.menu") and hasAnyAncestor(hasTestTag("home.continueWatching.item")), useUnmergedTree = true)[0].performClick(); waitForIdle()
        onNodeWithTag("video.menu.removeHistory").performScrollTo().performClick(); waitForIdle()
        onNodeWithText("Removed from history, also on YouTube").assertExists(); assertTrue(actions.calls.isEmpty())
        val end = System.currentTimeMillis() + 10_000
        while (actions.calls.isEmpty() && System.currentTimeMillis() < end) Thread.sleep(100)
        assertEquals(listOf("unwatch $first"), actions.calls.toList())
    }

    @Test fun notInterestedReachesYouTubeAfterTheUndoWindow() = runDesktopComposeUiTest(400, 800) {
        val actions = Recording()
        sendAwayTheSuggestion(buildFixture(withDownloads = false, actions = actions, reads = suggesting(suggestion)))
        onNodeWithText("Not interested. YouTube will suggest less like it.").assertExists()
        assertTrue(actions.calls.isEmpty())
        val end = System.currentTimeMillis() + 10_000
        while (actions.calls.isEmpty() && System.currentTimeMillis() < end) Thread.sleep(100)
        assertEquals(listOf("dismiss rec1 tok"), actions.calls.toList())
    }

    @Test fun undoneOrWithoutATokenNotInterestedStaysHere() {
        runDesktopComposeUiTest(400, 800) {
            val actions = Recording()
            sendAwayTheSuggestion(buildFixture(withDownloads = false, actions = actions, reads = suggesting(suggestion)))
            onNodeWithTag("undo.action").performClick(); waitForIdle()
            onNodeWithText("A recommended one").assertExists()
            Thread.sleep(com.greenaltambe.vela.ui.screens.MARK_WATCHED_UNDO_MS + 1_000)
            assertTrue(actions.calls.isEmpty(), "${actions.calls}")
        }
        runDesktopComposeUiTest(400, 800) {
            sendAwayTheSuggestion(buildFixture(withDownloads = false, actions = Recording(), reads = suggesting(suggestion.copy(notInterestedToken = null))))
            onNodeWithText("Not interested. Hidden from Home.").assertExists()
        }
    }
}

/** Account actions that only note what was asked of them. */
open class RecordingActions : AccountActions {
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    private fun log(s: String): ActionResult { calls += s; return ActionResult.Ok }
    override suspend fun subscribe(channelId: String) = log("subscribe $channelId")
    override suspend fun unsubscribe(channelId: String) = log("unsubscribe $channelId")
    override suspend fun rate(videoId: String, rating: VideoRating) = log("rate $videoId $rating")
    override suspend fun addToPlaylist(playlistId: String, videoId: String) = log("add $playlistId $videoId")
    override suspend fun removeFromPlaylist(playlistId: String, videoId: String) = log("remove $playlistId $videoId")
    override suspend fun createPlaylist(title: String) = log("create $title") to "PL1"
    override suspend fun renamePlaylist(playlistId: String, title: String) = log("rename $playlistId $title")
    override suspend fun deletePlaylist(playlistId: String) = log("delete $playlistId")
    override suspend fun markWatched(videoId: String, durationMs: Long) = log("watched $videoId")
    override suspend fun removeFromHistory(videoId: String, token: String?) = log("unwatch $videoId")
    override suspend fun notInterested(videoId: String, token: String) = log("dismiss $videoId $token")
}
