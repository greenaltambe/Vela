@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.extractor.VideoSummary
import org.junit.Test
import kotlin.test.assertEquals

/** YouTube's custom feeds from Home's chip row: made from a description, renamed, deleted after asking, and a refusal said. */
class YouTubeFeedsUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))

    /** An account whose feeds (an id that stays, and a name) are read and changed through the app's two interfaces. */
    private class Account : AccountReads, AccountActions by NoActions {
        private var feeds = listOf("1" to "Mine")
        val names get() = feeds.map { it.second }
        var refuse: String? = null
        val asked = mutableListOf<String>()
        /** How many reads of Home still answer as it was before the last change, as YouTube's can. */
        private var behind = 0
        private var old = feeds
        private fun change(next: List<Pair<String, String>>) { old = feeds; behind = 1; feeds = next }
        private fun listed() = if (behind > 0) { behind--; old } else feeds
        private fun chips() = listOf(HomeChip("All", null, true, HomeChipKind.ALL), HomeChip("Make a feed", "create", false, HomeChipKind.CREATE_CUSTOM_FEED)) +
            listed().map { (id, name) -> HomeChip(name, "tok-$name", false, HomeChipKind.CUSTOM_FEED, CustomFeedHandle(id, "p", "f", "d")) }
        override suspend fun home(chip: String?, continuation: String?) =
            HomePage(listOf(VideoSummary(chip ?: "home", "Title ${chip ?: "home"}", "UC", "A Channel")), null, if (chip == null) chips() else emptyList())
        override suspend fun recommended(): List<VideoSummary>? = null
        override suspend fun playlists(): List<AccountPlaylist>? = null
        override suspend fun playlistVideos(playlistId: String): List<VideoSummary>? = null
        override suspend fun createCustomFeed(description: String): Pair<ActionResult, String?> {
            asked += "create $description"
            refuse?.let { return ActionResult.Failed(it) to null }
            change(feeds + ("2" to "Chess")); return ActionResult.Ok to "Chess"
        }
        override suspend fun renameCustomFeed(feed: HomeChip, name: String): ActionResult { asked += "rename ${feed.label} $name"; change(feeds.map { if (it.second == feed.label) it.first to name else it }); return ActionResult.Ok }
        private var description = "chess endgames"
        override suspend fun customFeedDescription(feed: HomeChip): Pair<ActionResult, String?> { asked += "describe ${feed.label}"; return ActionResult.Ok to description }
        override suspend fun changeCustomFeed(feed: HomeChip, description: String): Pair<ActionResult, String?> {
            asked += "change ${feed.label} $description"
            this.description = description; change(feeds.map { if (it.second == feed.label) it.first to "Pasta" else it }); return ActionResult.Ok to "Pasta"
        }
        override suspend fun deleteCustomFeed(feed: HomeChip): ActionResult { asked += "delete ${feed.label}"; change(feeds.filter { it.second != feed.label }); return ActionResult.Ok }
    }

    private object NoActions : AccountActions {
        override suspend fun subscribe(channelId: String) = ActionResult.Ok
        override suspend fun unsubscribe(channelId: String) = ActionResult.Ok
        override suspend fun rate(videoId: String, rating: VideoRating) = ActionResult.Ok
        override suspend fun addToPlaylist(playlistId: String, videoId: String) = ActionResult.Ok
        override suspend fun removeFromPlaylist(playlistId: String, videoId: String) = ActionResult.Ok
        override suspend fun createPlaylist(title: String): Pair<ActionResult, String?> = ActionResult.Ok to null
        override suspend fun renamePlaylist(playlistId: String, title: String) = ActionResult.Ok
        override suspend fun deletePlaylist(playlistId: String) = ActionResult.Ok
    }

    private fun DesktopComposeUiTest.has(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun DesktopComposeUiTest.waitForTag(tag: String) = waitUntil(timeoutMillis = 5_000) { has(tag) }
    private fun DesktopComposeUiTest.gone(tag: String) = waitUntil(timeoutMillis = 5_000) { !has(tag) }
    private fun DesktopComposeUiTest.see(text: String) = waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    private fun DesktopComposeUiTest.tap(tag: String) { waitForTag(tag); onNodeWithTag(tag).performClick(); waitForIdle() }

    @Test fun aFeedIsMadeRenamedAndDeleted() = runDesktopComposeUiTest(900, 1600) {
        val youtube = Account()
        val f = buildFixture(withDownloads = false, reads = youtube, actions = youtube)
        f.services.accounts.addGoogle(GoogleIdentity("P", "p@example.com", null, "UC1"), jar)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitForTag("home.chip.Mine")

        // A refusal is said, and the sheet stays.
        tap("home.feed.new"); tap("home.feed.new.youtube")
        onNodeWithTag("ytfeed.description").performTextInput("chess endgames")
        youtube.refuse = "YouTube did not make the feed."
        tap("ytfeed.create"); see("YouTube did not make the feed."); waitForTag("ytfeed.sheet")
        youtube.refuse = null
        tap("ytfeed.create"); gone("ytfeed.sheet")
        waitForTag("home.chip.Chess"); waitForTag("home.chip.edit"); see("Title tok-Chess")

        // What it shows: the held description is offered, and YouTube's new name takes the chip's place.
        tap("home.chip.edit"); tap("ytfeed.change")
        waitForTag("ytfeed.description"); see("chess endgames")
        onNodeWithTag("ytfeed.update").assertIsNotEnabled()
        onNodeWithTag("ytfeed.description").performTextClearance(); onNodeWithTag("ytfeed.description").performTextInput("cooking pasta")
        tap("ytfeed.update"); gone("ytfeed.sheet")
        waitForTag("home.chip.Pasta"); gone("home.chip.Chess"); waitForTag("home.chip.edit"); see("Title tok-Pasta")

        tap("home.chip.edit")
        onNodeWithTag("ytfeed.name").performTextClearance(); onNodeWithTag("ytfeed.name").performTextInput("Endgames")
        tap("ytfeed.save"); gone("ytfeed.sheet")
        waitForTag("home.chip.Endgames"); gone("home.chip.Pasta"); waitForTag("home.chip.edit")

        tap("home.chip.edit"); tap("ytfeed.delete")
        assertEquals(listOf("Mine", "Endgames"), youtube.names, "not before it is confirmed")
        tap("ytfeed.confirm"); gone("home.chip.Endgames"); gone("home.chip.edit"); see("Title home")
        assertEquals(listOf("Mine"), youtube.names)
        assertEquals(listOf("create chess endgames", "create chess endgames", "describe Chess", "change Chess cooking pasta", "rename Pasta Endgames", "delete Endgames"), youtube.asked)
    }

    @Test fun signedOutNewFeedMakesOneOnThisDevice() = runDesktopComposeUiTest(900, 1600) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        tap("home.feed.new"); waitForTag("feed.sheet")
    }
}
