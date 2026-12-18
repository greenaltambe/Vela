@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Digital wellbeing: related videos and comments switched off on the video page, and the statistics page. */
class WellbeingUiTest {
    private val relatedCalls = AtomicInteger()
    private val commentCalls = AtomicInteger()
    private fun fixture() = buildFixture(withDownloads = false, extractorOverride = object : Extractor by FakeExtractor() {
        override suspend fun related(videoId: String): ExtractorResult<List<VideoSummary>> { if (videoId == FakeData.videos[0].id) relatedCalls.incrementAndGet(); return ExtractorResult.Success(FakeData.videos.drop(1).take(6)) }
        override suspend fun comments(videoId: String, sort: CommentSort, continuation: String?): ExtractorResult<CommentsPage> { if (videoId == FakeData.videos[0].id) commentCalls.incrementAndGet(); return ExtractorResult.Success(CommentsPage(FakeData.comments, null)) }
    })

    private fun ComposeUiTest.openVideo(f: Fixture) {
        setContent { AppUnderTest(f) }; waitForIdle()
        f.navigator.replaceWithVideo(FakeData.videos[0]); waitForIdle()
        mainClock.advanceTimeBy(1_500); waitForIdle()
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("video.title", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun byDefaultTheWideVideoPageShowsRelatedAndComments() = runDesktopComposeUiTest(1400, 1000) {
        val f = fixture()
        openVideo(f)
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("video.panel.next", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("video.panel.comments", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun hiddenRelatedAndCommentsAreNeitherShownNorFetched() = runDesktopComposeUiTest(1400, 1000) {
        val f = fixture()
        f.services.settings.set(Settings.hideRelated, true)
        f.services.settings.set(Settings.hideComments, true)
        openVideo(f)
        mainClock.advanceTimeBy(2_000); waitForIdle()
        assertTrue(onAllNodesWithTag("video.panel.next", useUnmergedTree = true).fetchSemanticsNodes().isEmpty() && onAllNodesWithText("Up next", useUnmergedTree = true).fetchSemanticsNodes().isEmpty(), "no related section")
        assertTrue(onAllNodesWithTag("video.panel.comments", useUnmergedTree = true).fetchSemanticsNodes().isEmpty(), "no comments")
        assertEquals(0, relatedCalls.get(), "related videos of this video were not asked for (Home's own shelves may ask for others)")
        assertEquals(0, commentCalls.get(), "comments were not asked for")
    }

    @Test fun theWellbeingPageGathersTheSettingsAndLeadsToStatisticsWhichAddUpTheHistory() = runDesktopComposeUiTest(800, 1200) {
        val f = fixture()
        // Today: 30 minutes of one channel, played through.
        f.services.history.markWatched("sv1", "UCstats", "One", 30 * 60_000L, f.services.clock.now())
        setContent { AppUnderTest(f) }; waitForIdle()
        f.navigator.push(Route.SettingsPage("wellbeing")); waitForIdle()
        onNodeWithText("Hide related videos", useUnmergedTree = true).assertExists()
        onNodeWithText("Autoplay next video", useUnmergedTree = true).assertExists()
        onNodeWithTag("settings.openLinked").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("stats.today", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        // The fixture's history has watches of its own today: the page shows what the history adds up to, the 30 minutes included.
        val now = f.services.clock.now(); val offset = f.services.utcOffsetMinutes()
        val today = com.greenaltambe.vela.wellbeing.watchStats(f.services.history.since(com.greenaltambe.vela.wellbeing.WatchStats.since(now, offset)), now, offset).todayMs
        assertTrue(today >= 30 * 60_000L)
        onNode(hasText(com.greenaltambe.vela.wellbeing.formatWatchTime(today)) and hasAnyAncestor(hasTestTag("stats.today")), useUnmergedTree = true).assertExists()
        assertEquals(7, onAllNodesWithTag("stats.day", useUnmergedTree = true).fetchSemanticsNodes().size)
        onNodeWithText("A channel you are not subscribed to", useUnmergedTree = true).assertExists()
    }
}
