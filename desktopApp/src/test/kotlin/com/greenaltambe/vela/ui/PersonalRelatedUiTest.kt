@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.auth.AccountPlaylist
import com.greenaltambe.vela.auth.AccountReads
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.extractor.VideoSummary
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The video page's related videos: the account's own suggestions when it may be used, YouTube's anonymous ones otherwise. */
class PersonalRelatedUiTest {
    private val mine = (1..3).map { VideoSummary("mine$it", "Picked for you $it", "UCm$it", "Mine $it", durationSeconds = 300) }
    private val asked = AtomicInteger()
    private fun reads(answer: List<VideoSummary>?) = object : AccountReads {
        override suspend fun recommended(): List<VideoSummary>? = null
        override suspend fun playlists(): List<AccountPlaylist>? = null
        override suspend fun playlistVideos(playlistId: String): List<VideoSummary>? = null
        override suspend fun related(videoId: String): List<VideoSummary>? { asked.incrementAndGet(); return answer }
    }

    private fun ComposeUiTest.sideTitles(): List<String> =
        onAllNodes(hasAnyAncestor(hasTestTag("video.side")) and hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { it.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }.orEmpty().map { t -> t.text } }

    private fun ComposeUiTest.openVideo(f: Fixture) {
        setContent { AppUnderTest(f) }; waitForIdle()
        f.navigator.replaceWithVideo(FakeData.videos[0]); waitForIdle()
        mainClock.advanceTimeBy(2_000); waitForIdle()
        waitUntil(timeoutMillis = 10_000) { sideTitles().any { it.startsWith("Picked for you") || it == FakeData.videos[1].title } }
    }

    @Test fun theAccountsSuggestionsWhenSignedIn() = runDesktopComposeUiTest(1400, 1000) {
        val f = buildFixture(withDownloads = false, reads = reads(mine))
        openVideo(f)
        val titles = sideTitles()
        assertTrue(mine.all { it.title in titles }, "account list shown: $titles")
        assertTrue(FakeData.videos[1].title !in titles, "not the anonymous list")
        assertEquals(1, asked.get())
    }

    @Test fun switchedOffTheAnonymousListAndTheAccountIsNotAsked() = runDesktopComposeUiTest(1400, 1000) {
        val f = buildFixture(withDownloads = false, reads = reads(mine))
        f.services.settings.set(Settings.accountPersonalizedRelated, false)
        openVideo(f)
        assertTrue(FakeData.videos[1].title in sideTitles())
        assertEquals(0, asked.get())
    }

    @Test fun aFailedAccountReadFallsBackToTheAnonymousList() = runDesktopComposeUiTest(1400, 1000) {
        val f = buildFixture(withDownloads = false, reads = reads(null))
        openVideo(f)
        assertTrue(FakeData.videos[1].title in sideTitles())
        assertEquals(1, asked.get())
    }

    @Test fun incognitoNeverAsksTheAccount() = runDesktopComposeUiTest(1400, 1000) {
        val f = buildFixture(withDownloads = false, reads = reads(mine))
        f.services.incognito.set(true)
        openVideo(f)
        assertTrue(FakeData.videos[1].title in sideTitles())
        assertEquals(0, asked.get())
    }
}
