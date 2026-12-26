@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.extractor.VideoSummary
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeSourceUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))
    private class Reads(var answer: List<VideoSummary>?) : AccountReads {
        var calls = 0
        /** When set, [home] serves these pages by their continuation ("" is the first page) instead of [answer]. */
        var pages: Map<String, HomePage>? = null
        val continuationsAsked = mutableListOf<String?>()
        /** The chips' first pages, by chip token. */
        var chipPages: Map<String, HomePage> = emptyMap()
        val chipsAsked = mutableListOf<String>()
        override suspend fun home(chip: String?, continuation: String?): HomePage? {
            val p = pages ?: return super.home(chip, continuation)
            calls++
            if (chip != null) { chipsAsked += chip; return chipPages[chip] }
            continuationsAsked += continuation
            return p[continuation ?: ""]
        }
        override suspend fun recommended(): List<VideoSummary>? { calls++; return answer }
        override suspend fun playlists(): List<AccountPlaylist>? = null
        override suspend fun playlistVideos(playlistId: String): List<VideoSummary>? = null
    }
    private val rec = listOf(VideoSummary("rec1", "A recommended one", "UCr", "Rec Channel"))
    private fun signIn(f: Fixture) = f.services.accounts.addGoogle(GoogleIdentity("P", "p@example.com", null, "UC1"), jar)

    @Test fun signedInShowsRecommendedFromTheAccount() = runDesktopComposeUiTest(800, 1000) {
        val reads = Reads(rec); val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("A recommended one").assertIsDisplayed() }.isSuccess }
        // (Home no longer prints a "Recommended" heading; the account's video being shown is the evidence.)
    }

    @Test fun aFailedAccountFeedSaysSoWithRetryAndExploreAndNeverShowsTrending() = runDesktopComposeUiTest(800, 1000) {
        val reads = Reads(null); val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("Your feed could not be loaded right now.", substring = true).assertIsDisplayed() }.isSuccess }
        onNodeWithTag("home.explore", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, onAllNodesWithText(FakeData.videos.first().title, substring = true).fetchSemanticsNodes().size, "Trending must not stand in for the feed")
        assertTrue(reads.calls >= 1)
    }

    @Test fun anAccountWithNoRecommendationsSaysSoAndOffersExplore() = runDesktopComposeUiTest(800, 1000) {
        val reads = Reads(emptyList()); val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("Your account has no recommendations yet.", substring = true).assertIsDisplayed() }.isSuccess }
        onNodeWithText("Browse Explore").assertExists()
        assertEquals(0, onAllNodesWithText(FakeData.videos.first().title, substring = true).fetchSemanticsNodes().size)
    }

    @Test fun theAccountFeedPagesByItsOwnContinuationAndNeverAppendsTrending() = runDesktopComposeUiTest(800, 1000) {
        val reads = Reads(null)
        reads.pages = mapOf(
            "" to HomePage(rec, "next-1"),
            "next-1" to HomePage(listOf(VideoSummary("rec2", "Second page video", "UCr", "Rec Channel")), null),
        )
        val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithText("Second page video").assertExists() }.isSuccess }
        assertEquals(listOf<String?>(null, "next-1"), reads.continuationsAsked, "the first page, then its continuation, then nothing: the feed ended")
        assertEquals(0, onAllNodesWithText(FakeData.videos.first().title, substring = true).fetchSemanticsNodes().size, "no Trending after the feed's last page")
    }

    @Test fun signedOutHomeHasNoFeedJustShelvesAndASignInCard() = runDesktopComposeUiTest(800, 1000) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("home.signin", useUnmergedTree = true).assertExists() }.isSuccess }
        onNodeWithTag("home.signin.button", useUnmergedTree = true).assertExists()
        onNodeWithTag("home.signin.explore", useUnmergedTree = true).assertExists()
        // (Shelves may show videos of their own; what must be gone is a stand-in feed and its "Trending" note.)
        assertEquals(0, onAllNodesWithTag("home.note", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test fun signedOutNeverAsksTheAccount() = runDesktopComposeUiTest(800, 1000) {
        val reads = Reads(rec)
        val signedOut = buildFixture(withDownloads = false, reads = reads)
        setContent { AppUnderTest(signedOut) }; waitForIdle()
        assertEquals(0, reads.calls, "signed out = Trending, no account call")
    }

    /** The account feed of whatever region is set when it is asked; [hold] keeps a request waiting until it is completed. */
    private class RegionReads(private val region: () -> String) : AccountReads {
        val asked = mutableListOf<String>()
        var hold: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        override suspend fun home(chip: String?, continuation: String?): HomePage {
            val now = region(); asked += now
            hold?.takeIf { now == "US" }?.await()
            return HomePage(listOf(VideoSummary("v-$now", "A video for $now", "UCr", "Rec Channel")), null)
        }
        override suspend fun recommended(): List<VideoSummary>? = null
        override suspend fun playlists(): List<AccountPlaylist>? = null
        override suspend fun playlistVideos(playlistId: String): List<VideoSummary>? = null
    }

    @Test fun changingTheRegionLoadsHomeAgainOnceAndDropsTheOldList() = runDesktopComposeUiTest(800, 1000) {
        lateinit var f: Fixture
        val reads = RegionReads { f.services.settings.resolve(Settings.contentRegion) }
        f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("A video for US").fetchSemanticsNodes().isNotEmpty() }
        f.services.settings.set(Settings.contentRegion, "IN"); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("A video for IN").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0, onAllNodesWithText("A video for US").fetchSemanticsNodes().size)
        assertEquals(listOf("US", "IN"), reads.asked, "one load for each region")
    }

    @Test fun theNewRegionsListStartsAtTheTop() = runDesktopComposeUiTest(400, 800) {
        fun page(region: String) = HomePage((1..30).map { VideoSummary("$region-$it", "$region video number $it", "UCr", "Rec Channel") }, null)
        val reads = Reads(null).also { it.pages = mapOf("" to page("US")) }
        val home = com.greenaltambe.vela.ui.screens.HomeFeedStore()
        val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { com.greenaltambe.vela.App(f.services, f.navigator, homeFeed = home) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("US video number 1").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("home.list").performScrollToIndex(20); waitForIdle()
        reads.pages = mapOf("" to page("IN"))
        f.services.settings.set(Settings.contentRegion, "IN"); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { home.videos.items.firstOrNull()?.id == "IN-1" }; waitForIdle()
        assertEquals(0, home.scroll.index, "the old list's position must not carry over")
        onNodeWithText("IN video number 1").assertExists()
    }

    @Test fun anAnswerForTheOldRegionThatArrivesLateIsNotShown() = runDesktopComposeUiTest(800, 1000) {
        lateinit var f: Fixture
        val reads = RegionReads { f.services.settings.resolve(Settings.contentRegion) }
        val late = kotlinx.coroutines.CompletableDeferred<Unit>(); reads.hold = late
        f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { reads.asked.isNotEmpty() }
        f.services.settings.set(Settings.contentRegion, "IN"); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("A video for IN").fetchSemanticsNodes().isNotEmpty() }
        late.complete(Unit); waitForIdle()
        assertEquals(0, onAllNodesWithText("A video for US").fetchSemanticsNodes().size)
        onNodeWithText("A video for IN").assertExists()
    }

    @Test fun withYouTubesChipsSwitchedOffHomeIsJustTheFeedWithTheFilterButton() = runDesktopComposeUiTest(800, 1000) {
        val reads = chipReads(); val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        f.services.settings.set(Settings.homeYoutubeChips, false)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("A recommended one").assertExists() }.isSuccess }
        onNodeWithTag("home.filter", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, onAllNodesWithTag("home.chip.ALL", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, onAllNodesWithTag("home.chip.My feed", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test fun theChipRowStaysAboveTheListSignedOutWithOnlyTheFilterButton() = runDesktopComposeUiTest(800, 1000) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        runCatching { waitUntil(timeoutMillis = 3_000) { onAllNodesWithTag("home.chips", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() } }
            .onFailure { println("TREE>> " + onRoot(useUnmergedTree = true).printToString(40)); throw it }
        onNodeWithTag("home.chips", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag("home.filter", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, onAllNodesWithTag("home.chip.ALL", useUnmergedTree = true).fetchSemanticsNodes().size, "signed out has no YouTube chips")
    }

    private val chipRow = listOf(
        HomeChip("Make a feed", "tok-create", false, HomeChipKind.CREATE_CUSTOM_FEED),
        HomeChip("All", null, true, HomeChipKind.ALL),
        HomeChip("My feed", "tok-my", false, HomeChipKind.CUSTOM_FEED),
        HomeChip("Empty one", "tok-empty", false, HomeChipKind.TOPIC),
    )
    private fun chipReads(): Reads = Reads(null).also { r ->
        r.pages = mapOf("" to HomePage(rec, null, chipRow))
        r.chipPages = mapOf(
            "tok-my" to HomePage(listOf(VideoSummary("my1", "Custom feed video", "UCm", "My Channel")), null),
            "tok-empty" to HomePage(emptyList(), null),
        )
    }

    @Test fun signedInShowsYouTubesChipsAndTheCreateChipIsLeftOut() = runDesktopComposeUiTest(800, 1000) {
        val reads = chipReads(); val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("home.chip.My feed", useUnmergedTree = true).assertIsDisplayed() }.isSuccess }
        onNodeWithTag("home.chip.ALL", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, onAllNodesWithTag("home.chip.Make a feed", useUnmergedTree = true).fetchSemanticsNodes().size, "creating a custom feed is not offered here")
        onNodeWithText("A recommended one").assertExists()
    }

    @Test fun aChipLoadsItsOwnFeedAndAllComesBackWithoutAskingAgain() = runDesktopComposeUiTest(800, 1000) {
        val reads = chipReads(); val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("home.chip.My feed", useUnmergedTree = true).assertIsDisplayed() }.isSuccess }
        onNodeWithTag("home.chip.My feed", useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("Custom feed video").assertExists() }.isSuccess }
        assertEquals(listOf("tok-my"), reads.chipsAsked)
        assertEquals(0, onAllNodesWithText("A recommended one").fetchSemanticsNodes().size, "the chip shows its own list, not the feed")
        val callsBefore = reads.calls
        onNodeWithTag("home.chip.ALL", useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("A recommended one").assertExists() }.isSuccess }
        assertEquals(callsBefore, reads.calls, "the feed that was open is shown again from memory")
    }

    @Test fun aChipWithNothingInItIsLeftOutOfTheRow() = runDesktopComposeUiTest(800, 1000) {
        val reads = chipReads(); val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("home.chip.Empty one", useUnmergedTree = true).assertIsDisplayed() }.isSuccess }
        onNodeWithTag("home.chip.Empty one", useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("Nothing in \"Empty one\"", substring = true).assertExists() }.isSuccess }
        assertEquals(0, onAllNodesWithTag("home.chip.Empty one", useUnmergedTree = true).fetchSemanticsNodes().size)
        onNodeWithText("Show all").performClick()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("A recommended one").assertExists() }.isSuccess }
    }

    @Test fun theFilterMenuNarrowsTheListOnTopOfTheOpenChip() = runDesktopComposeUiTest(800, 1000) {
        val reads = chipReads(); reads.pages = mapOf("" to HomePage(listOf(
            VideoSummary("long", "A long video", "UCr", "Rec Channel", durationSeconds = 3_000), VideoSummary("short", "A short video", "UCr", "Rec Channel", durationSeconds = 300)), null, chipRow))
        val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithText("A long video").assertExists() }.isSuccess }
        onNodeWithTag("home.filter", useUnmergedTree = true).performClick()
        onNodeWithTag("home.filter.SHORT", useUnmergedTree = true).performClick(); waitForIdle()
        onNodeWithText("A short video").assertExists()
        assertEquals(0, onAllNodesWithText("A long video").fetchSemanticsNodes().size)
    }

    @Test fun firstLoadShowsOnlyTheListsPlaceholdersNotShelfPlaceholdersOnTopOfThem() = runDesktopComposeUiTest(800, 1000) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }
        // At most 3 list placeholders and, while the feed has not answered, no shelf placeholder at all.
        val skeletons = onAllNodesWithTag("skeleton", useUnmergedTree = true).fetchSemanticsNodes().size
        val shelves = onAllNodesWithTag("carousel.skeleton", useUnmergedTree = true).fetchSemanticsNodes().size
        assertTrue(skeletons <= 3, "list placeholders: $skeletons")
        assertTrue(shelves == 0 || skeletons == 0, "shelf placeholders ($shelves) must not sit over list placeholders ($skeletons)")
    }

    /** Serves [page] once [hold] is completed. */
    private class SlowReads(private val page: HomePage?) : AccountReads {
        val hold = kotlinx.coroutines.CompletableDeferred<Unit>()
        override suspend fun home(chip: String?, continuation: String?): HomePage? { hold.await(); return page }
        override suspend fun recommended(): List<VideoSummary>? = null
        override suspend fun playlists(): List<AccountPlaylist>? = null
        override suspend fun playlistVideos(playlistId: String): List<VideoSummary>? = null
    }
    private fun saved(f: Fixture) = com.greenaltambe.vela.home.SavedHome(f.services.database, f.services.activeId, f.services.clock)

    @Test fun lastTimesListShowsUntilTheNewOneIsThere() = runDesktopComposeUiTest(800, 1000) {
        val reads = SlowReads(HomePage(rec, null)); val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        saved(f).save("US", listOf(VideoSummary("old1", "A video from last time", "UCr", "Rec Channel")))
        setContent { AppUnderTest(f) }
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("A video from last time").fetchSemanticsNodes().isNotEmpty() }
        reads.hold.complete(Unit)
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("A recommended one").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0, onAllNodesWithText("A video from last time").fetchSemanticsNodes().size, "the new list took its place")
        waitUntil(timeoutMillis = 3_000) { saved(f).load("US").videos.items.map { it.id } == listOf("rec1") }
    }

    @Test fun lastTimesListStaysWithANoteWhenTheNewOneCannotBeLoaded() = runDesktopComposeUiTest(800, 1000) {
        val reads = SlowReads(null); val f = buildFixture(withDownloads = false, reads = reads); signIn(f)
        saved(f).save("US", listOf(VideoSummary("old1", "A video from last time", "UCr", "Rec Channel")))
        setContent { AppUnderTest(f) }
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("A video from last time").fetchSemanticsNodes().isNotEmpty() }
        reads.hold.complete(Unit)
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithTag("home.note", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("A video from last time").assertIsDisplayed()
    }

    private class Profiles(var page: String? = null) : com.greenaltambe.vela.auth.AccountProfiles {
        override fun current() = page?.let { com.greenaltambe.vela.auth.ChosenProfile(com.greenaltambe.vela.auth.AccountProfile("Second", it), verified = true) }
        override suspend fun list(): List<com.greenaltambe.vela.auth.AccountProfile>? = null
        override suspend fun select(profile: com.greenaltambe.vela.auth.AccountProfile?) = com.greenaltambe.vela.auth.ActionResult.Ok
    }

    @Test fun anotherProfileDoesNotSeeTheListOfTheOneBefore() = runDesktopComposeUiTest(800, 1000) {
        val profiles = Profiles()
        var answer = HomePage(rec, null); var hold: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        val reads = object : AccountReads {
            override suspend fun home(chip: String?, continuation: String?): HomePage? { hold?.await(); return answer }
            override suspend fun recommended(): List<VideoSummary>? = null
            override suspend fun playlists(): List<AccountPlaylist>? = null
            override suspend fun playlistVideos(playlistId: String): List<VideoSummary>? = null
        }
        val f = buildFixture(withDownloads = false, reads = reads, profiles = profiles); signIn(f)
        setContent { AppUnderTest(f) }
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("A recommended one").fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 3_000) { !saved(f).load("US").isEmpty }
        f.navigator.selectTab(com.greenaltambe.vela.ui.nav.Route.Library); waitForIdle()
        profiles.page = "page2"
        val slow = kotlinx.coroutines.CompletableDeferred<Unit>(); hold = slow
        answer = HomePage(listOf(VideoSummary("p2", "For the second profile", "UCr", "Rec Channel")), null)
        f.navigator.selectTab(com.greenaltambe.vela.ui.nav.Route.Home); waitForIdle(); mainClock.advanceTimeBy(1_000); waitForIdle()
        assertEquals(0, onAllNodesWithText("A recommended one").fetchSemanticsNodes().size)
        slow.complete(Unit)
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("For the second profile").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun incognitoNeitherShowsNorKeepsTheList() = runDesktopComposeUiTest(800, 1000) {
        val f = buildFixture(withDownloads = false, reads = Reads(rec)); signIn(f)
        saved(f).save("US", listOf(VideoSummary("old1", "A video from last time", "UCr", "Rec Channel")))
        f.services.incognito.set(true)
        setContent { AppUnderTest(f) }; waitForIdle()
        assertEquals(0, onAllNodesWithText("A video from last time").fetchSemanticsNodes().size)
        assertEquals(listOf("old1"), saved(f).load("US").videos.items.map { it.id })
    }
}
