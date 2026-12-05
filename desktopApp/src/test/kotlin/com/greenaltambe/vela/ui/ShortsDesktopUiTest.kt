@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Shorts player on a computer (report 240): the next Shorts' streams are looked up ahead, YouTube's keys work, and a wheel or touchpad moves one Short per gesture. */
class ShortsDesktopUiTest {
    private class Tube : Extractor by FakeExtractor() {
        val streamsAsked = mutableListOf<String>()
        private val inner = FakeExtractor()
        override suspend fun shortsFeed(seed: String?, continuation: String?) =
            ExtractorResult.Success(Page((1..8).map { VideoSummary("s$it", "Short $it", "UC$it", "Channel $it", isShort = true) }, null))
        override suspend fun streams(videoId: String): ExtractorResult<StreamSet> { synchronized(streamsAsked) { streamsAsked += videoId }; return inner.streams(videoId) }
        override suspend fun trending(continuation: String?) = ExtractorResult.Success(Page(emptyList<VideoSummary>(), null))
    }

    private fun DesktopComposeUiTest.open(tube: Tube): Fixture {
        val f = buildFixture(withDownloads = false, extractorOverride = tube)
        f.navigator.selectTab(Route.Shorts)
        setContent { AppUnderTest(f) }; waitForIdle()
        return f
    }
    private fun Fixture.playing() = services.player!!.session.media.value?.videoId
    private fun DesktopComposeUiTest.waitPlaying(f: Fixture, id: String) = waitUntil("playing $id (is ${f.playing()})", 5_000) { f.playing() == id }
    private fun DesktopComposeUiTest.press(key: Key) { onRoot().performKeyInput { pressKey(key) }; waitForIdle() }

    @Test fun theNextShortsStreamsAreLookedUpAheadAndUsed() = runDesktopComposeUiTest(412, 900) {
        val tube = Tube()
        val f = open(tube)
        waitPlaying(f, "s1")
        waitUntil("s2 and s3 asked ahead (${tube.streamsAsked})", 5_000) { tube.streamsAsked.containsAll(listOf("s2", "s3")) }
        press(Key.DirectionDown); waitPlaying(f, "s2")
        waitUntil(timeoutMillis = 5_000) { f.services.player!!.session.state.value is com.greenaltambe.vela.player.SessionState.Ready }
        assertEquals(1, tube.streamsAsked.count { it == "s2" }, "the Short swiped to used its prefetched streams: ${tube.streamsAsked}")
    }

    @Test fun youtubesShortsKeysWork() = runDesktopComposeUiTest(412, 900) {
        val f = open(Tube())
        waitPlaying(f, "s1")
        press(Key.DirectionDown); waitPlaying(f, "s2")
        press(Key.PageDown); waitPlaying(f, "s3")
        press(Key.DirectionUp); waitPlaying(f, "s2")
        val session = f.services.player!!.session
        waitUntil(timeoutMillis = 5_000) { f.controller.state.value.status == PlaybackStatus.PLAYING }
        press(Key.Spacebar)
        assertEquals(PlaybackStatus.PAUSED, f.controller.state.value.status)
        press(Key.K)
        assertEquals(PlaybackStatus.PLAYING, f.controller.state.value.status)
        val wasMuted = session.muted.value
        press(Key.M)
        assertEquals(!wasMuted, session.muted.value)
        f.controller.seekTo(20_000); waitForIdle()
        press(Key.DirectionRight)
        assertEquals(25_000L, f.controller.state.value.positionMs)
        press(Key.J)
        assertEquals(15_000L, f.controller.state.value.positionMs)
    }

    @Test fun oneWheelGestureMovesOneShort() = runDesktopComposeUiTest(412, 900) {
        val f = open(Tube())
        waitPlaying(f, "s1")
        // A burst of scrolling (a touchpad swipe and its momentum) moves one Short.
        onNodeWithTag("shorts.pager").performMouseInput { repeat(12) { scroll(0.4f); advanceEventTime(16) } }
        mainClock.advanceTimeBy(1_000); waitForIdle()
        waitPlaying(f, "s2")
        // A little scrolling alone does not move.
        onNodeWithTag("shorts.pager").performMouseInput { scroll(0.3f) }
        mainClock.advanceTimeBy(1_000); waitForIdle()
        assertEquals("s2", f.playing())
        // The next gesture after a pause moves one more; scrolling up goes back.
        onNodeWithTag("shorts.pager").performMouseInput { advanceEventTime(500); scroll(1f) }
        mainClock.advanceTimeBy(1_000); waitForIdle()
        waitPlaying(f, "s3")
        onNodeWithTag("shorts.pager").performMouseInput { advanceEventTime(500); scroll(-1f) }
        mainClock.advanceTimeBy(1_000); waitForIdle()
        waitPlaying(f, "s2")
        assertTrue(true)
    }
}
