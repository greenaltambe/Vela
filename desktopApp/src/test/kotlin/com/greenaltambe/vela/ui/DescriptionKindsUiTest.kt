@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.*
import androidx.compose.ui.text.LinkAnnotation
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoInfo
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Clicking the kinds of link a description holds (report 239), shaped as NewPipe gives YouTube's: "0:00" of this video comes without a time and
 * must seek; a video chip carries `t=0` and must open that video, not seek this one; a hashtag opens Vela's search.
 */
class DescriptionKindsUiTest {
    /** A real-looking id: only those are YouTube addresses. */
    private val here = "dQw4w9WgXcQ"
    private val other = "NIk_0AW5hFU"
    private val raw = "<a href=\"https://www.youtube.com/watch?v=$here\">0:00</a> Intro<br>" +
        "<a href=\"https://www.youtube.com/watch?v=$here&amp;t=100\">1:40</a> Middle<br>" +
        "See <a href=\"https://www.youtube.com/watch?v=$other&amp;t=0\">There Is Something Faster Than Light</a><br>" +
        "<a href=\"https://www.youtube.com/hashtag/rust\">#Rust</a>"
    private class Outside : UriHandler { val opened = mutableListOf<String>(); override fun openUri(uri: String) { opened += uri } }

    private fun ComposeUiTest.open(): Pair<Fixture, Outside> {
        val outside = Outside()
        val f = buildFixture(withDownloads = false, extractorOverride = object : Extractor by FakeExtractor() {
            override suspend fun videoInfo(videoId: String) = ExtractorResult.Success(VideoInfo(videoId, "A video", raw, "UC1", "Someone", 600, 1000, 10))
        })
        setContent { CompositionLocalProvider(LocalUriHandler provides outside) { AppUnderTest(f) } }; waitForIdle()
        f.navigator.replaceWithVideo(FakeData.videos[0].copy(id = here)); waitForIdle()
        mainClock.advanceTimeBy(1_500); waitForIdle()
        onNodeWithTag("video.titleBlock").performClick(); waitForIdle()
        return f to outside
    }

    private fun ComposeUiTest.click(match: (LinkAnnotation) -> Boolean) {
        onNodeWithTag("video.description", useUnmergedTree = true).performFirstLinkClick { match(it.item) }; waitForIdle()
    }

    @Test fun zeroWithoutATimeSeeksToTheStart() = runDesktopComposeUiTest(400, 900) {
        val (f, outside) = open()
        f.controller.seekTo(300_000)
        click { (it as? LinkAnnotation.Clickable)?.tag == "t=0" }
        assertEquals(0L, f.controller.state.value.positionMs)
        assertEquals(here, f.navigator.nowPlaying?.id, "still this video")
        assertTrue(outside.opened.isEmpty())
    }

    @Test fun aVideoChipOpensThatVideoAndDoesNotSeek() = runDesktopComposeUiTest(400, 900) {
        val (f, outside) = open()
        click { (it as? LinkAnnotation.Url)?.url?.contains(other) == true }
        waitUntil(timeoutMillis = 5_000) { f.navigator.nowPlaying?.id == other }
        assertTrue(outside.opened.isEmpty())
    }

    @Test fun aHashtagOpensTheSearch() = runDesktopComposeUiTest(400, 900) {
        val (f, outside) = open()
        click { (it as? LinkAnnotation.Url)?.url?.contains("/hashtag/") == true }
        waitUntil(timeoutMillis = 5_000) { f.navigator.current is Route.Search }
        assertEquals("#rust", (f.navigator.current as Route.Search).query)
        assertTrue(outside.opened.isEmpty())
    }
}
